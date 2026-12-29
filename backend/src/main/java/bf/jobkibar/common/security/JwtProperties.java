package bf.jobkibar.common.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Paramètres des jetons. Une configuration invalide empêche le démarrage.
 *
 * @param candidateRefreshTokenTtl durée sans ouvrir l'application après laquelle un candidat doit se reconnecter
 */
@ConfigurationProperties("jobkibar.security.jwt")
public record JwtProperties(String secret, String issuer, Duration accessTokenTtl, Duration refreshTokenTtl,
        Duration candidateRefreshTokenTtl) {

    private static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException(
                    "JOBKIBAR_JWT_SECRET doit contenir au moins " + MIN_SECRET_BYTES + " caractères aléatoires.");
        }
        requirePositive(accessTokenTtl, "JOBKIBAR_JWT_ACCESS_TTL");
        requirePositive(refreshTokenTtl, "JOBKIBAR_JWT_REFRESH_TTL");
        requirePositive(candidateRefreshTokenTtl, "JOBKIBAR_JWT_CANDIDATE_REFRESH_TTL");
    }

    private static void requirePositive(Duration duration, String variable) {
        if (duration == null || !duration.isPositive()) {
            throw new IllegalArgumentException(variable + " doit être une durée positive, par exemple PT15M.");
        }
    }

    /** Masque la clé : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "JwtProperties[issuer=" + issuer + ", accessTokenTtl=" + accessTokenTtl
                + ", refreshTokenTtl=" + refreshTokenTtl
                + ", candidateRefreshTokenTtl=" + candidateRefreshTokenTtl + "]";
    }
}
