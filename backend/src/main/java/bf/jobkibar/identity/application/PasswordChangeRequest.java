package bf.jobkibar.identity.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(
        @NotBlank @Size(max = 200) String currentPassword,
        @NotBlank @Size(max = 200) String newPassword) {

    /** Masque les mots de passe : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "PasswordChangeRequest[]";
    }
}
