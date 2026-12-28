package bf.jobkibar.collection.application;

import bf.jobkibar.common.validation.WebUrl;
import bf.jobkibar.recruitment.domain.NoticeLanguage;
import bf.jobkibar.recruitment.domain.NoticeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Offre trouvée par le collecteur. Laisser à null ce que la source ne dit pas : rien ne doit être supposé.
 *
 * @param sourceUrl        page de l'offre, sur le site de la source
 * @param reference        à fournir seulement si la page présente plusieurs offres : valeur stable qui les distingue
 * @param description      texte original, sans mise en forme HTML
 * @param organizationName nom de l'organisme tel qu'écrit par la source
 */
public record CollectedOfferRequest(
        @NotNull UUID sourceId,
        @NotNull @Size(max = 1000) @WebUrl String sourceUrl,
        @Size(max = 100) String reference,
        @NotBlank @Size(max = 300) String title,
        @Size(max = 50_000) String description,
        NoticeLanguage language,
        @Size(max = 200) String organizationName,
        String countryCode,
        String categoryCode,
        LocalDate publicationDate,
        NoticeType type,
        LocalDate deadline,
        @Positive Integer positionCount,
        @Size(max = 150) String educationLevel,
        @Size(max = 150) String locality,
        @Size(max = 1000) @WebUrl String applicationUrl) {
}
