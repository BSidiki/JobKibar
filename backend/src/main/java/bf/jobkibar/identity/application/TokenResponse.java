package bf.jobkibar.identity.application;

import java.util.List;
import java.util.UUID;

/**
 * Jetons remis après une connexion ou un renouvellement.
 *
 * @param expiresIn        durée de vie du jeton d'accès, en secondes
 * @param refreshExpiresIn durée de vie du jeton de renouvellement, en secondes
 */
public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        long refreshExpiresIn,
        UserSummary user) {

    /** @param mustChangePassword vrai : les jetons ne permettent que de changer le mot de passe provisoire */
    public record UserSummary(
            UUID id, String email, String fullName, List<String> roles, boolean mustChangePassword) {
    }

    @Override
    public String toString() {
        return "TokenResponse[user=" + user + "]";
    }
}
