package bf.jobkibar.identity.application;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Inscription d'un candidat.
 *
 * @param fullName     nom et prénoms, facultatifs
 * @param phone        numéro international, facultatif
 * @param termsVersion version des conditions d'utilisation et de la politique de confidentialité acceptées
 */
public record RegistrationRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 200) String password,
        @Size(max = 100) String fullName,
        @Pattern(regexp = CandidateProfileRequest.PHONE, message = CandidateProfileRequest.PHONE_EXPECTED)
        String phone,
        @NotBlank @Size(max = 30) String termsVersion) {

    /** Masque le mot de passe : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "RegistrationRequest[email=" + email + "]";
    }
}
