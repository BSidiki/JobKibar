package bf.jobkibar.identity.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.common.security.JwtProperties;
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

    private final AppUserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final UserEventRepository events;
    private final LoginThrottle loginThrottle;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer accessTokenIssuer;
    private final JwtProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final String decoyHash;

    AuthService(AppUserRepository users, RefreshTokenRepository refreshTokens, UserEventRepository events,
            LoginThrottle loginThrottle, PasswordEncoder passwordEncoder, AccessTokenIssuer accessTokenIssuer,
            JwtProperties properties, Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.events = events;
        this.loginThrottle = loginThrottle;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenIssuer = accessTokenIssuer;
        this.properties = properties;
        this.clock = clock;
        this.decoyHash = passwordEncoder.encode(randomToken());
    }

    /** Compte inconnu, désactivé ou mot de passe faux : la réponse et le temps de calcul sont les mêmes. */
    @Transactional
    public TokenResponse login(LoginRequest request) {
        Credentials credentials = users.findCredentialsByEmail(AppUser.normalizeEmail(request.email())).orElse(null);
        boolean passwordMatches = passwordEncoder.matches(
                request.password(), credentials == null ? decoyHash : credentials.getPasswordHash());
        if (credentials == null || !passwordMatches) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        AppUser user = lockUnchanged(credentials).orElseThrow(() -> new ApiException(ErrorCode.INVALID_CREDENTIALS));
        Instant now = clock.instant();
        if (user.isTemporaryPasswordExpired(now)) {
            throw ApiException.invalidCredentials(
                    "Ce mot de passe provisoire a expiré. Demandez-en un nouveau à un super administrateur.");
        }
        user.recordLogin(now);
        refreshTokens.deleteExpired(user.getId(), now);
        return issueTokens(user, UUID.randomUUID(), now);
    }

    /**
     * Échange un jeton de renouvellement contre une nouvelle paire. Présenter un jeton déjà utilisé
     * révèle un possible vol : toute la famille est révoquée. Cette révocation doit être enregistrée
     * malgré l'exception, d'où {@code noRollbackFor}.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public TokenResponse refresh(RefreshRequest request) {
        RefreshToken token = lockAccountAndFind(request)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REFRESH_TOKEN));
        Instant now = clock.instant();
        AppUser user = token.getUser();
        if (token.isRevoked() || !user.isEnabled()) {
            log.warn("Jeton de renouvellement refusé et famille révoquée pour le compte {}", user.getId());
            refreshTokens.revokeFamily(token.getFamilyId(), now);
            throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        if (token.isExpired(now)) {
            throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        token.revoke(now);
        return issueTokens(user, token.getFamilyId(), now);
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
        if (!PasswordPolicy.accepts(request.newPassword())) {
            throw refused("newPassword", "PasswordPolicy", "Choisissez entre " + PasswordPolicy.MIN_LENGTH + " et "
                    + PasswordPolicy.MAX_BYTES + " caractères ; une lettre accentuée compte double.");
        }
        if (request.newPassword().equals(request.currentPassword())) {
            throw refused("newPassword", "Unchanged", "Choisissez un mot de passe différent de l'actuel.");
        }
        Credentials credentials = users.findCredentialsById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
        loginThrottle.guard(address, credentials.getEmail(), () -> {
            if (!passwordEncoder.matches(request.currentPassword(), credentials.getPasswordHash())) {
                throw refused("currentPassword", "WrongPassword", "Le mot de passe actuel est incorrect.");
            }
            return null;
        });
        String newHash = passwordEncoder.encode(request.newPassword());
        AppUser user = lockUnchanged(credentials).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
        Instant now = clock.instant();
        user.changePassword(newHash);
        refreshTokens.revokeAll(userId, now);
        events.save(new UserEvent(userId, UserAction.CHANGE_PASSWORD, null, userId, now));
        return issueTokens(user, UUID.randomUUID(), now);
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

    private TokenResponse issueTokens(AppUser user, UUID familyId, Instant now) {
        String refreshToken = randomToken();
        refreshTokens.save(new RefreshToken(
                user, familyId, hash(refreshToken), now, now.plus(properties.refreshTokenTtl())));
        return new TokenResponse(
                accessTokenIssuer.issue(user, now),
                refreshToken,
                "Bearer",
                properties.accessTokenTtl().toSeconds(),
                properties.refreshTokenTtl().toSeconds(),
                new TokenResponse.UserSummary(user.getId(), user.getEmail(), user.getFullName(), user.getRoleCodes(),
                        user.mustChangePassword()));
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
