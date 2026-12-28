package bf.jobkibar.recruitment.application;

import bf.jobkibar.common.validation.WebUrl;
import bf.jobkibar.recruitment.domain.NoticeLanguage;
import bf.jobkibar.recruitment.domain.NoticeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Contenu d'un avis. Seul le titre est exigé pour un brouillon ; laisser à null ce que la source ne dit pas.
 *
 * @param description     texte brut, à échapper à l'affichage
 * @param sourceUrl       page où l'avis original peut être vérifié
 * @param publicationDate date indiquée par la source
 * @param version         version relue de l'avis, obligatoire en modification, ignorée à la création
 */
public record NoticeRequest(
        @NotBlank @Size(max = 300) String title,
        @Size(max = 50_000) String description,
        NoticeLanguage language,
        UUID organizationId,
        UUID countryId,
        UUID categoryId,
        UUID sourceId,
        @Size(max = 1000) @WebUrl String sourceUrl,
        LocalDate publicationDate,
        NoticeType type,
        LocalDate deadline,
        @Positive Integer positionCount,
        @Size(max = 150) String educationLevel,
        @Size(max = 150) String locality,
        @Size(max = 1000) @WebUrl String applicationUrl,
        Long version) {
}
