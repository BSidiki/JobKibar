package bf.jobkibar.collection.application;

import bf.jobkibar.common.validation.WebUrl;
import bf.jobkibar.recruitment.domain.NoticeLanguage;
import bf.jobkibar.recruitment.domain.NoticeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Offre d'une liste importée par un administrateur. Laisser à null ce que la liste ne dit pas.
 *
 * @param sourceUrl        avis d'origine ; une offre déjà enregistrée à cette adresse n'est pas créée de nouveau
 * @param organizationName nom de l'organisme tel qu'écrit dans la liste
 * @param comment          informations sans champ correspondant, gardées dans l'historique de l'avis
 */
public record ImportedOfferRequest(
        @NotNull @Size(max = 1000) @WebUrl String sourceUrl,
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
        @Size(max = 1000) @WebUrl String applicationUrl,
        @Size(max = 1000) String comment) {
}
