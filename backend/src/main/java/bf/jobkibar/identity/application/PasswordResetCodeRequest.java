package bf.jobkibar.identity.application;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** @param language langue de l'e-mail, {@code fr} par défaut */
public record PasswordResetCodeRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @Pattern(regexp = "fr|en") String language) {
}
