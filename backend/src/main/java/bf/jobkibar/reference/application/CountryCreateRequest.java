package bf.jobkibar.reference.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CountryCreateRequest(
        @NotNull @Pattern(regexp = "^[A-Z]{2}$", message = "doit être un code ISO de deux lettres majuscules")
        String code,
        @NotBlank @Size(max = 100) String nameFr,
        @NotBlank @Size(max = 100) String nameEn,
        @NotNull Boolean active) {
}
