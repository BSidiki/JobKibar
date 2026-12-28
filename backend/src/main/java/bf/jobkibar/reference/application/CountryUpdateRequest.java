package bf.jobkibar.reference.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Le code n'est pas modifiable : les clients et les futurs avis s'y réfèrent. */
public record CountryUpdateRequest(
        @NotBlank @Size(max = 100) String nameFr,
        @NotBlank @Size(max = 100) String nameEn,
        @NotNull Boolean active) {
}
