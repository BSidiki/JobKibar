package bf.jobkibar.reference.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CategoryCreateRequest(
        @NotNull @Pattern(regexp = "^[A-Z][A-Z0-9_]{0,49}$", message = "doit commencer par une majuscule et ne contenir que des majuscules, chiffres et _ (50 caractères au plus)")
        String code,
        @NotBlank @Size(max = 150) String nameFr,
        @NotBlank @Size(max = 150) String nameEn,
        @NotNull Boolean active) {
}
