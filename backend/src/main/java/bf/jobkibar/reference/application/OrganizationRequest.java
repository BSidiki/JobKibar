package bf.jobkibar.reference.application;

import bf.jobkibar.common.validation.WebUrl;
import bf.jobkibar.reference.domain.OrganizationSector;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * @param countryId absent pour un organisme régional ou international
 * @param sector    absent s'il n'est pas connu
 */
public record OrganizationRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 30) String acronym,
        UUID countryId,
        @Size(max = 500) @WebUrl String websiteUrl,
        OrganizationSector sector,
        @NotNull Boolean active) {
}
