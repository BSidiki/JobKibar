package bf.jobkibar.identity.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import bf.jobkibar.common.security.JwtProperties;
import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.domain.RefreshToken;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import bf.jobkibar.identity.infrastructure.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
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
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer accessTokenIssuer;
    private final JwtProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final String decoyHash;

    AuthService(AppUserRepository users, RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder,
            AccessTokenIssuer accessTokenIssuer, JwtProperties properties, Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenIssuer = accessTokenIssuer;
        this.properties = properties;
        this.clock = clock;
        this.decoyHash = passwordEncoder.encode(randomToken());
    }

    /** Compte inconnu, désactivé ou mot de passe faux : la réponse et le temps de calcul sont les mêmes. */
    @Transactional
    public TokenResponse login(LoginRequest request) {
        AppUser user = users.findByEmail(AppUser.normalizeEmail(request.email())).orElse(null);
        boolean passwordMatches = passwordEncoder.matches(
                request.password(), user == null ? decoyHash : user.getPasswordHash());
        if (user == null || !passwordMatches || !user.isEnabled()) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        Instant now = clock.instant();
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
        RefreshToken token = refreshTokens.findByTokenHash(hash(request.refreshToken()))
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
        refreshTokens.findByTokenHash(hash(request.refreshToken()))
                .ifPresent(token -> refreshTokens.revokeFamily(token.getFamilyId(), clock.instant()));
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
                new TokenResponse.UserSummary(user.getEmail(), user.getFullName(), user.getRoleCodes()));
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
