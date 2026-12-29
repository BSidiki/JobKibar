package bf.jobkibar.identity.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import bf.jobkibar.identity.domain.AccountType;
import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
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

    CandidateAccountService(AppUserRepository users, AuthService authService, RegistrationThrottle throttle,
            PasswordEncoder passwordEncoder) {
        this.users = users;
        this.authService = authService;
        this.throttle = throttle;
        this.passwordEncoder = passwordEncoder;
    }

    /** Crée le compte et ouvre aussitôt une session. L'adresse e-mail reste à vérifier (voir EmailCodeService). */
    @Transactional
    public TokenResponse register(RegistrationRequest request, String address) {
        PasswordPolicy.require(AccountType.CANDIDATE, "password", request.password());
        throttle.acquire(address);
        if (users.existsByTypeAndEmail(AccountType.CANDIDATE, AppUser.normalizeEmail(request.email()))) {
            throw ApiException.conflict("Un compte existe déjà avec cette adresse e-mail.");
        }
        AppUser user = users.saveAndFlush(AppUser.candidate(
                request.email(), passwordEncoder.encode(request.password()), request.fullName()));
        return authService.openSession(user);
    }

    @Transactional
    public void rename(UUID userId, CandidateNameRequest request) {
        users.findAndLock(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED))
                .introduce(request.fullName());
    }

    /** Efface définitivement le compte, ses sessions et tout ce qui lui est rattaché. */
    @Transactional
    public void delete(UUID userId, AccountDeletionRequest request, String address) {
        users.delete(authService.confirmPassword(userId, "password", request.password(), address));
    }
}
