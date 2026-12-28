package bf.jobkibar.reference.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Le code n'est pas modifiable : les clients et les futurs avis s'y réfèrent. */
public record CategoryUpdateRequest(
        @NotBlank @Size(max = 150) String nameFr,
        @NotBlank @Size(max = 150) String nameEn,
        @NotNull Boolean active) {
}
