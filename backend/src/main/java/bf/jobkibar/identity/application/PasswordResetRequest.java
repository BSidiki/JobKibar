package bf.jobkibar.identity.application;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordResetRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 20) String code,
        @NotBlank @Size(max = 200) String newPassword) {

    /** Masque le code et le mot de passe : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "PasswordResetRequest[email=" + email + "]";
    }
}
