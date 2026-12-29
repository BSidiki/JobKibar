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

    /**
     * @param phone              numéro donné par un candidat, ou {@code null}
     * @param mustChangePassword vrai : les jetons ne permettent que de changer le mot de passe provisoire
     * @param emailVerified      toujours faux pour un administrateur, dont l'adresse n'est pas vérifiée
     */
    public record UserSummary(UUID id, String email, String fullName, String phone, List<String> roles,
            boolean mustChangePassword, boolean emailVerified) {

        @Override
        public String toString() {
            return "UserSummary[id=" + id + "]";
        }
    }

    @Override
    public String toString() {
        return "TokenResponse[user=" + user + "]";
    }
}
