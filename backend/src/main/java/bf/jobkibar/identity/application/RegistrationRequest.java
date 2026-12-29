package bf.jobkibar.identity.application;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Inscription d'un candidat. Rien d'autre n'est demandé : aucune autre donnée n'est utile aux favoris. */
public record RegistrationRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 200) String password) {

    /** Masque le mot de passe : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "RegistrationRequest[email=" + email + "]";
    }
}
