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
 * Offre d'une liste importée par un administrateur. Laisser à null ce que la liste ne dit pas.
 *
 * @param sourceUrl        avis d'origine ; une offre déjà enregistrée à cette adresse n'est pas créée de nouveau
 * @param organizationName nom de l'organisme tel qu'écrit dans la liste
 * @param organizationId   organisme choisi par l'administrateur ; à défaut, il est cherché d'après son nom
 * @param createOrganization vrai pour créer l'organisme cité s'il n'est pas trouvé
 * @param createSource     vrai pour créer la source, d'après le site de l'avis d'origine, si aucune n'y correspond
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
        UUID organizationId,
        Boolean createOrganization,
        Boolean createSource,
        @Size(max = 1000) String comment) {
}
