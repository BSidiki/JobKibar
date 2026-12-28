package bf.jobkibar.identity.application;

import bf.jobkibar.identity.domain.AppUser;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** @param temporaryPasswordExpiresAt absent dès que la personne a choisi son propre mot de passe */
public record UserResponse(
        UUID id, String email, String fullName, List<String> roles, boolean active,
        Instant temporaryPasswordExpiresAt, Instant lastLoginAt, Instant createdAt, Instant updatedAt) {

    static UserResponse of(AppUser user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRoleCodes(),
                user.isEnabled(), user.getTemporaryPasswordExpiresAt(), user.getLastLoginAt(),
                user.getCreatedAt(), user.getUpdatedAt());
    }
}
