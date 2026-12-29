package bf.jobkibar.identity.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.common.mail.Mailer;
import bf.jobkibar.identity.domain.AccountType;
import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.domain.EmailCode;
import bf.jobkibar.identity.domain.EmailCodePurpose;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import bf.jobkibar.identity.infrastructure.AppUserRepository.Credentials;
import bf.jobkibar.identity.infrastructure.EmailCodeRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Vérification de l'adresse et mot de passe oublié d'un candidat, par un code à six chiffres envoyé par e-mail. */
@Service
public class EmailCodeService {

    private static final int CODE_BOUND = 1_000_000;

    private final AppUserRepository users;
    private final EmailCodeRepository codes;
    private final AuthService authService;
    private final EmailCodeThrottle throttle;
    private final PasswordEncoder passwordEncoder;
    private final Mailer mailer;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    EmailCodeService(AppUserRepository users, EmailCodeRepository codes, AuthService authService,
            EmailCodeThrottle throttle, PasswordEncoder passwordEncoder, Mailer mailer,
            TransactionTemplate transaction, Clock clock) {
        this.users = users;
        this.codes = codes;
        this.authService = authService;
        this.throttle = throttle;
        this.passwordEncoder = passwordEncoder;
        this.mailer = mailer;
        this.transaction = transaction;
        this.clock = clock;
    }

    public void requestVerification(UUID userId, VerificationCodeRequest request, String address) {
        mailer.requireConfigured();
        throttle.acquire(address);
        send(userId, EmailCodePurpose.VERIFICATION, request.language(), user -> {
            if (user.isEmailVerified()) {
                throw ApiException.conflict("Cette adresse e-mail est déjà vérifiée.");
            }
        }, wait -> {
            throw ApiException.tooManyRequests("Un code a déjà été envoyé. Patientez avant d'en demander un autre.", wait);
        });
    }

    /**
     * Ne dit ni si l'adresse a un compte, ni si un code vient déjà de partir. Seul un échec d'envoi est signalé :
     * la personne attendrait sinon un message qui n'arrivera pas.
     */
    public void requestPasswordReset(PasswordResetCodeRequest request, String address) {
        mailer.requireConfigured();
        throttle.acquire(address);
        findCandidate(request.email()).ifPresent(userId -> send(
                userId, EmailCodePurpose.PASSWORD_RESET, request.language(), user -> { }, wait -> { }));
    }

    /** L'échec est compté malgré l'exception, d'où {@code noRollbackFor}. */
    @Transactional(noRollbackFor = ApiException.class)
    public void verify(UUID userId, VerificationRequest request) {
        AppUser user = users.findAndLock(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
        if (!user.isEmailVerified()) {
            redeem(userId, EmailCodePurpose.VERIFICATION, request.code());
            user.verifyEmail(clock.instant());
        }
    }

    /** Lire le code prouve aussi que l'adresse est la bonne : elle devient vérifiée. */
    @Transactional(noRollbackFor = ApiException.class)
    public TokenResponse resetPassword(PasswordResetRequest request) {
        PasswordPolicy.require(AccountType.CANDIDATE, "newPassword", request.newPassword());
        AppUser user = findCandidate(request.email()).flatMap(users::findAndLock).filter(AppUser::isEnabled)
                .orElseThrow(EmailCodeService::refused);
        redeem(user.getId(), EmailCodePurpose.PASSWORD_RESET, request.code());
        user.verifyEmail(clock.instant());
        return authService.replacePassword(user, request.newPassword());
    }

    private Optional<UUID> findCandidate(String email) {
        return users.findCredentials(AccountType.CANDIDATE, AppUser.normalizeEmail(email)).map(Credentials::getId);
    }

    private void redeem(UUID userId, EmailCodePurpose purpose, String submitted) {
        EmailCode code = codes.findByUserIdAndPurpose(userId, purpose)
                .filter(found -> found.isUsable(clock.instant()))
                .orElseThrow(EmailCodeService::refused);
        // Un code recopié en deux groupes de trois chiffres reste bon.
        if (!passwordEncoder.matches(submitted.replaceAll("\\s", ""), code.getCodeHash())) {
            code.recordFailure();
            throw refused();
        }
        code.consume();
    }

    /** Code faux, expiré, déjà utilisé ou essayé trop de fois, ou adresse sans compte : la réponse est la même. */
    private static ApiException refused() {
        return ApiException.invalid(List.of(
                new FieldViolation("code", "InvalidCode", "Ce code est incorrect ou n'est plus valable.")));
    }

    /**
     * Le code est enregistré avant l'envoi, qui peut durer plusieurs secondes et reste donc hors de la transaction.
     *
     * @param check    refuse l'envoi selon l'état du compte
     * @param tooEarly appelé, à la place de l'envoi, si les limites d'envoi sont atteintes
     */
    private void send(UUID userId, EmailCodePurpose purpose, String language,
            Consumer<AppUser> check, Consumer<Duration> tooEarly) {
        String code = "%06d".formatted(random.nextInt(CODE_BOUND));
        String hash = passwordEncoder.encode(code);
        Function<AppUser, String> save = user -> {
            check.accept(user);
            Instant now = clock.instant();
            Optional<EmailCode> previous = codes.findByUserIdAndPurpose(userId, purpose);
            Duration wait = previous.map(sent -> sent.waitBeforeNext(now)).orElse(Duration.ZERO);
            if (wait.isPositive()) {
                tooEarly.accept(wait.plusSeconds(1));
                return null;
            }
            previous.ifPresentOrElse(sent -> sent.replace(hash, now),
                    () -> codes.save(new EmailCode(userId, purpose, hash, now)));
            return user.getEmail();
        };
        String email = transaction.execute(status -> users.findAndLock(userId).filter(AppUser::isEnabled)
                .map(save).orElse(null));
        if (email == null) {
            return;
        }
        EmailCodeMessage message = EmailCodeMessage.of(purpose, language, code);
        try {
            mailer.send(email, message.subject(), message.text());
        } catch (ApiException ex) {
            // Rien n'est parti : la personne peut réessayer sans attendre.
            transaction.executeWithoutResult(status -> users.findAndLock(userId)
                    .flatMap(user -> codes.findByUserIdAndPurpose(userId, purpose))
                    .filter(saved -> hash.equals(saved.getCodeHash()))
                    .ifPresent(codes::delete));
            throw ex;
        }
    }
}
