package bf.jobkibar.recruitment.application;

import bf.jobkibar.recruitment.domain.NoticeAction;
import bf.jobkibar.recruitment.domain.NoticeLanguage;
import bf.jobkibar.recruitment.domain.NoticeStatus;
import bf.jobkibar.recruitment.domain.NoticeType;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Vue d'administration.
 *
 * @param version        à renvoyer dans la prochaine modification ou action
 * @param missingFields  champs à compléter avant de soumettre l'avis à vérification
 * @param collectedAt           dépôt par la collecte assistée, absent pour un avis saisi à la main
 * @param collectedOrganization nom de l'organisme tel qu'écrit par la source collectée
 * @param allowedActions actions possibles au statut actuel
 */
public record NoticeResponse(
        UUID id, long version, NoticeStatus status, String title, String description, NoticeLanguage language,
        UUID organizationId, String organizationName, UUID countryId, String countryCode,
        UUID categoryId, String categoryCode, UUID sourceId, String sourceName, String sourceUrl,
        LocalDate publicationDate, NoticeType type, LocalDate deadline, Integer positionCount,
        String educationLevel, String locality, String applicationUrl,
        UUID validatedBy, String validatedByName, Instant validatedAt, Instant publishedAt,
        Instant collectedAt, String collectedOrganization,
        List<String> missingFields, List<NoticeAction> allowedActions, Instant createdAt, Instant updatedAt) {

    static NoticeResponse of(RecruitmentNotice notice, String validatorName) {
        var organization = notice.getOrganization();
        var country = notice.getCountry();
        var category = notice.getCategory();
        var source = notice.getSource();
        var collected = notice.getCollected();
        return new NoticeResponse(notice.getId(), notice.getVersion(), notice.getStatus(), notice.getTitle(),
                notice.getDescription(), notice.getLanguage(),
                organization == null ? null : organization.getId(),
                organization == null ? null : organization.getName(),
                country == null ? null : country.getId(), country == null ? null : country.getCode(),
                category == null ? null : category.getId(), category == null ? null : category.getCode(),
                source == null ? null : source.getId(), source == null ? null : source.getName(),
                notice.getSourceUrl(), notice.getPublicationDate(), notice.getType(), notice.getDeadline(),
                notice.getPositionCount(), notice.getEducationLevel(), notice.getLocality(),
                notice.getApplicationUrl(), notice.getValidatedBy(), validatorName, notice.getValidatedAt(),
                notice.getPublishedAt(), collected == null ? null : collected.collectedAt(),
                collected == null ? null : collected.organizationName(), notice.missingFields(), NoticeAction.allowedFrom(notice.getStatus()),
                notice.getCreatedAt(), notice.getUpdatedAt());
    }
}
