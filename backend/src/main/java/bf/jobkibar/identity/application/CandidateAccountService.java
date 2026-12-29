package bf.jobkibar.identity.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import bf.jobkibar.identity.domain.AccountType;
import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Inscription et suppression d'un compte par le candidat lui-même. */
@Service
public class CandidateAccountService {

    private final AppUserRepository users;
    private final AuthService authService;
    private final RegistrationThrottle throttle;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    CandidateAccountService(AppUserRepository users, AuthService authService, RegistrationThrottle throttle,
            PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.authService = authService;
        this.throttle = throttle;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    /** Crée le compte et ouvre aussitôt une session. L'adresse e-mail reste à vérifier (voir EmailCodeService). */
    @Transactional
    public TokenResponse register(RegistrationRequest request, String address) {
        PasswordPolicy.require(AccountType.CANDIDATE, "password", request.password());
        throttle.acquire(address);
        if (users.existsByTypeAndEmail(AccountType.CANDIDATE, AppUser.normalizeEmail(request.email()))) {
            throw ApiException.conflict("Un compte existe déjà avec cette adresse e-mail.");
        }
        AppUser user = AppUser.candidate(request.email(), passwordEncoder.encode(request.password()));
        user.introduce(request.fullName(), request.phone());
        user.acceptTerms(request.termsVersion(), clock.instant());
        users.saveAndFlush(user);
        return authService.openSession(user);
    }

    @Transactional
    public void updateProfile(UUID userId, CandidateProfileRequest request) {
        users.findAndLock(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED))
                .introduce(request.fullName(), request.phone());
    }

    /** Efface définitivement le compte, ses sessions et tout ce qui lui est rattaché. */
    @Transactional
    public void delete(UUID userId, AccountDeletionRequest request, String address) {
        users.delete(authService.confirmPassword(userId, "password", request.password(), address));
    }
}
