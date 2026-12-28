package bf.jobkibar.reference.application;

import bf.jobkibar.common.validation.WebUrl;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** @param collectionAuthorized vrai si la collecte assistée est autorisée sur cette source */
public record SourceRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull @Size(max = 500) @WebUrl String url,
        UUID countryId,
        UUID organizationId,
        @NotNull Boolean collectionAuthorized,
        @NotNull Boolean active) {
}
