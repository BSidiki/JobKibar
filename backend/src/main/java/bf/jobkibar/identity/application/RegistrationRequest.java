package bf.jobkibar.identity.application;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Inscription d'un candidat.
 *
 * @param fullName prénom, facultatif : il ne sert qu'à saluer la personne dans l'application
 */
public record RegistrationRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 200) String password,
        @Size(max = 60) String fullName) {

    /** Masque le mot de passe : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "RegistrationRequest[email=" + email + "]";
    }
}
