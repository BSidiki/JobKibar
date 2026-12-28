package bf.jobkibar.identity.application;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 200) String password) {

    /** Masque le mot de passe : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + "]";
    }
}
