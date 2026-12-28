package bf.jobkibar.reference.application;

import bf.jobkibar.common.validation.WebUrl;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** @param countryId absent pour un organisme régional ou international */
public record OrganizationRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 30) String acronym,
        UUID countryId,
        @Size(max = 500) @WebUrl String websiteUrl,
        @NotNull Boolean active) {
}
