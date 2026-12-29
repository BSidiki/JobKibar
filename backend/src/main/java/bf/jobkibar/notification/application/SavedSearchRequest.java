package bf.jobkibar.notification.application;

import bf.jobkibar.recruitment.domain.NoticeType;
import bf.jobkibar.reference.domain.OrganizationSector;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * Mêmes critères que la recherche publique, sauf les dates : figées, elles videraient la recherche avec le temps.
 *
 * @param language langue des e-mails, {@code fr} par défaut
 */
public record SavedSearchRequest(
        @NotBlank @Size(max = 80) String name,
        @NotNull Boolean alertEnabled,
        @Pattern(regexp = "fr|en") String language,
        @Size(max = 100) String q,
        @Size(max = 50) List<@NotNull String> country,
        @Size(max = 50) List<@NotNull String> category,
        @Size(max = 50) List<@NotNull NoticeType> type,
        @Size(max = 50) List<@NotNull OrganizationSector> sector,
        UUID organizationId,
        @Size(max = 100) String educationLevel,
        @Size(max = 100) String locality) {
}
