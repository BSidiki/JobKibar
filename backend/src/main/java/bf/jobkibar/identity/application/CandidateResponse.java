package bf.jobkibar.identity.application;

import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.domain.CandidateState;
import bf.jobkibar.identity.domain.PhoneCountry;
import java.time.Instant;
import java.util.UUID;

/**
 * Compte candidat vu par un SUPER_ADMIN.
 *
 * @param fullName {@code null} si le candidat ne l'a pas donné ; de même pour {@code phone}
 * @param country  d'après l'indicatif du téléphone ; {@code null} s'il est inconnu
 */
public record CandidateResponse(UUID id, String email, String fullName, String phone, PhoneCountry country,
        CandidateState state, boolean emailVerified, Instant createdAt, Instant lastLoginAt) {

    static CandidateResponse of(AppUser user) {
        return new CandidateResponse(user.getId(), user.getEmail(), user.getFullName(), user.getPhone(),
                PhoneCountry.of(user.getPhone()).orElse(null), user.getCandidateState(), user.isEmailVerified(),
                user.getCreatedAt(), user.getLastLoginAt());
    }
}
