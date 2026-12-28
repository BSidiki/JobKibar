package bf.jobkibar.identity.application;

import java.util.List;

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

    public record UserSummary(String email, String fullName, List<String> roles) {
    }

    @Override
    public String toString() {
        return "TokenResponse[user=" + user + "]";
    }
}
