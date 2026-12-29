package bf.jobkibar.identity.application;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Connexion d'un candidat, avec son adresse e-mail ou son téléphone.
 *
 * @param phone numéro international, sans espace
 */
public record CandidateLoginRequest(
        @Email @Size(max = 254) String email,
        @Pattern(regexp = CandidateProfileRequest.PHONE, message = CandidateProfileRequest.PHONE_EXPECTED)
        String phone,
        @NotBlank @Size(max = 200) String password) {

    @JsonIgnore
    @AssertTrue(message = "Indiquez une adresse e-mail ou un téléphone, pas les deux.")
    public boolean isIdentified() {
        return isGiven(email) != isGiven(phone);
    }

    boolean byPhone() {
        return isGiven(phone);
    }

    /** Ce que la personne a saisi, pour compter ses échecs. */
    public String identifier() {
        return byPhone() ? phone : email;
    }

    private static boolean isGiven(String value) {
        return value != null && !value.isBlank();
    }

    /** Masque les données personnelles : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "CandidateLoginRequest[]";
    }
}
