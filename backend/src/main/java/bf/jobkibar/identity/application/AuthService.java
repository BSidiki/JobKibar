package bf.jobkibar.identity.application;

import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.common.security.JwtProperties;
import bf.jobkibar.identity.domain.AccountType;
import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.domain.RefreshToken;
import bf.jobkibar.identity.domain.UserAction;
import bf.jobkibar.identity.domain.UserEvent;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import bf.jobkibar.identity.infrastructure.AppUserRepository.Credentials;
import bf.jobkibar.identity.infrastructure.RefreshTokenRepository;
import bf.jobkibar.identity.infrastructure.UserEventRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final int REFRESH_TOKEN_BYTES = 32;
    /** Comptes essayés pour un même téléphone. */
    private static final int ACCOUNTS_PER_PHONE = 3;

    private final AppUserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final UserEventRepository events;
    private final AuditTrail audit;
    private final LoginThrottle loginThrottle;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer accessTokenIssuer;
    private final JwtProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final String decoyHash;

    AuthService(AppUserRepository users, RefreshTokenRepository refreshTokens, UserEventRepository events,
            AuditTrail audit, LoginThrottle loginThrottle, PasswordEncoder passwordEncoder,
            AccessTokenIssuer accessTokenIssuer, JwtProperties properties, Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.events = events;
        this.audit = audit;
        this.loginThrottle = loginThrottle;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenIssuer = accessTokenIssuer;
        this.properties = properties;
        this.clock = clock;
        this.decoyHash = passwordEncoder.encode(randomToken());
    }

    /** Compte inconnu, désactivé ou mot de passe faux : la réponse et le temps de calcul sont les mêmes. */
    @Transactional
    public TokenResponse login(AccountType type, LoginRequest request) {
        Credentials credentials =
                users.findCredentials(type, AppUser.normalizeEmail(request.email())).orElse(null);
        boolean passwordMatches = passwordEncoder.matches(
                request.password(), credentials == null ? decoyHash : credentials.getPasswordHash());
        if (credentials == null || !passwordMatches) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        return open(type, credentials);
    }

    /**
     * Connecte un candidat par son e-mail ou son téléphone. Un téléphone n'est pas vérifié et plusieurs comptes peuvent
     * donc le porter : c'est le mot de passe qui désigne le bon. Donner le numéro d'un autre ne permet ainsi ni d'ouvrir
     * son compte, ni de l'empêcher de se connecter. Le nombre d'empreintes calculées est fixe : la durée de la réponse
     * ne dit pas si le numéro est connu.
     */
    @Transactional
    public TokenResponse loginCandidate(CandidateLoginRequest request) {
        if (!request.byPhone()) {
            return login(AccountType.CANDIDATE, new LoginRequest(request.email(), request.password()));
        }
        List<Credentials> candidates = users.findCredentialsByPhone(request.phone(), ACCOUNTS_PER_PHONE);
        Credentials found = null;
        for (int i = 0; i < ACCOUNTS_PER_PHONE; i++) {
            Credentials credentials = i < candidates.size() ? candidates.get(i) : null;
            boolean matches = passwordEncoder.matches(
                    request.password(), credentials == null ? decoyHash : credentials.getPasswordHash());
            if (matches && credentials != null && found == null) {
                found = credentials;
            }
        }
        if (found == null) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        return open(AccountType.CANDIDATE, found);
    }

    private TokenResponse open(AccountType type, Credentials credentials) {
        AppUser user = lockUnchanged(credentials).orElseThrow(() -> new ApiException(ErrorCode.INVALID_CREDENTIALS));
        Instant now = clock.instant();
        if (user.isTemporaryPasswordExpired(now)) {
            throw ApiException.invalidCredentials(
                    "Ce mot de passe provisoire a expiré. Demandez-en un nouveau à un super administrateur.");
        }
        if (type == AccountType.ADMIN) {
            audit.loggedIn(user.getId(), user.getFullName());
        }
        return openSession(user, now);
    }

    TokenResponse openSession(AppUser user) {
        return openSession(user, clock.instant());
    }

    private TokenResponse openSession(AppUser user, Instant now) {
        user.recordLogin(now);
        refreshTokens.deleteExpired(user.getId(), now);
        return issueTokens(user, UUID.randomUUID(), now, null);
    }

    /**
     * Échange un jeton de renouvellement contre une nouvelle paire. Présenter un jeton déjà utilisé
     * révèle un possible vol : toute la famille est révoquée. Cette révocation doit être enregistrée
     * malgré l'exception, d'où {@code noRollbackFor}.
     *
     * <p>Sur un réseau mobile, la réponse se perd souvent. Un candidat peut donc représenter un jeton échangé tant
     * que son successeur n'a pas servi : ce successeur est alors remplacé. Dès que deux personnes utilisent la même
     * session, l'une d'elles présente un jeton dont le successeur a servi, et la famille est révoquée.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public TokenResponse refresh(RefreshRequest request) {
        RefreshToken token = lockAccountAndFind(request)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REFRESH_TOKEN));
        Instant now = clock.instant();
        AppUser user = token.getUser();
        RefreshToken current = token.isRevoked() ? unusedSuccessor(token).orElse(null) : token;
        if (current == null || !user.isEnabled()) {
            log.warn("Jeton de renouvellement refusé et famille révoquée pour le compte {}", user.getId());
            refreshTokens.revokeFamily(token.getFamilyId(), now);
            throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        if (token.isExpired(now)) {
            throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        current.revoke(now);
        // Une session de candidat dure des mois sans nouvelle connexion : le ménage se fait donc ici aussi.
        refreshTokens.deleteExpired(user.getId(), now);
        return issueTokens(user, token.getFamilyId(), now, token);
    }

    private Optional<RefreshToken> unusedSuccessor(RefreshToken token) {
        return token.getUser().getType() == AccountType.CANDIDATE && token.getSuccessorId() != null
                ? refreshTokens.findById(token.getSuccessorId()).filter(successor -> !successor.isRevoked())
                : Optional.empty();
    }

    /** Révoque toute la session. Un jeton inconnu est ignoré : le client est déjà déconnecté. */
    @Transactional
    public void logout(RefreshRequest request) {
        lockAccountAndFind(request)
                .ifPresent(token -> refreshTokens.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    /**
     * Remplace le mot de passe de la personne connectée, ferme toutes ses sessions et en ouvre une nouvelle. Les essais
     * du mot de passe actuel sont limités comme ceux de la connexion : un jeton volé ne permet pas de le deviner.
     */
    @Transactional
    public TokenResponse changePassword(UUID userId, PasswordChangeRequest request, String address) {
        if (request.newPassword().equals(request.currentPassword())) {
            throw refused("newPassword", "Unchanged", "Choisissez un mot de passe différent de l'actuel.");
        }
        Credentials credentials = findCredentials(userId);
        PasswordPolicy.require(credentials.getType(), "newPassword", request.newPassword());
        checkPassword(credentials, "currentPassword", request.currentPassword(), address);
        String newHash = passwordEncoder.encode(request.newPassword());
        AppUser user = lockUnchanged(credentials).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
        Instant now = clock.instant();
        user.changePassword(newHash);
        refreshTokens.revokeAll(userId, now);
        if (user.getType() == AccountType.ADMIN) {
            events.save(new UserEvent(userId, UserAction.CHANGE_PASSWORD, null, userId, now));
        }
        return issueTokens(user, UUID.randomUUID(), now, null);
    }

    /** Remplace le mot de passe d'un compte déjà verrouillé, ferme toutes ses sessions et en ouvre une nouvelle. */
    TokenResponse replacePassword(AppUser user, String newPassword) {
        Instant now = clock.instant();
        user.changePassword(passwordEncoder.encode(newPassword));
        refreshTokens.revokeAll(user.getId(), now);
        return openSession(user, now);
    }

    /** Verrouille et renvoie le compte de la personne connectée si ce mot de passe, saisi dans ce champ, est le sien. */
    AppUser confirmPassword(UUID userId, String field, String password, String address) {
        Credentials credentials = findCredentials(userId);
        checkPassword(credentials, field, password, address);
        return lockUnchanged(credentials).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
    }

    private Credentials findCredentials(UUID userId) {
        return users.findCredentialsById(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
    }

    private void checkPassword(Credentials credentials, String field, String password, String address) {
        loginThrottle.guard(credentials.getType(), address, credentials.getEmail(), () -> {
            if (!passwordEncoder.matches(password, credentials.getPasswordHash())) {
                throw refused(field, "WrongPassword", "Le mot de passe actuel est incorrect.");
            }
            return null;
        });
    }

    /**
     * Le calcul de l'empreinte dure une fraction de seconde : le compte n'est verrouillé qu'ensuite, et refusé s'il a
     * été désactivé ou si son mot de passe a changé entre-temps.
     */
    private Optional<AppUser> lockUnchanged(Credentials credentials) {
        return users.findAndLock(credentials.getId())
                .filter(user -> user.isEnabled() && user.getPasswordHash().equals(credentials.getPasswordHash()));
    }

    /** Le verrou du compte empêche aussi d'échanger deux fois un même jeton en parallèle. */
    private Optional<RefreshToken> lockAccountAndFind(RefreshRequest request) {
        String tokenHash = hash(request.refreshToken());
        return refreshTokens.findUserIdByTokenHash(tokenHash)
                .flatMap(users::findAndLock)
                .flatMap(user -> refreshTokens.findByTokenHash(tokenHash));
    }

    private static ApiException refused(String field, String code, String message) {
        return ApiException.invalid(List.of(new FieldViolation(field, code, message)));
    }

    /** @param replaced jeton échangé, ou {@code null} à l'ouverture d'une session */
    private TokenResponse issueTokens(AppUser user, UUID familyId, Instant now, RefreshToken replaced) {
        Duration refreshTtl = user.getType() == AccountType.CANDIDATE
                ? properties.candidateRefreshTokenTtl() : properties.refreshTokenTtl();
        String refreshToken = randomToken();
        RefreshToken saved = refreshTokens.save(
                new RefreshToken(user, familyId, hash(refreshToken), now, now.plus(refreshTtl)));
        if (replaced != null) {
            replaced.replaceWith(saved);
        }
        return new TokenResponse(
                accessTokenIssuer.issue(user, now),
                refreshToken,
                "Bearer",
                properties.accessTokenTtl().toSeconds(),
                refreshTtl.toSeconds(),
                new TokenResponse.UserSummary(user.getId(), user.getEmail(), user.getFullName(), user.getPhone(),
                        user.getRoleCodes(), user.mustChangePassword(), user.isEmailVerified()));
    }

    private String randomToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Un simple SHA-256 suffit : le jeton est aléatoire sur 256 bits, contrairement à un mot de passe. */
    private static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 indisponible", ex);
        }
    }
}
