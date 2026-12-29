package bf.jobkibar.recruitment.application;

import bf.jobkibar.document.application.DocumentResponse;
import bf.jobkibar.recruitment.domain.NoticeLanguage;
import bf.jobkibar.recruitment.domain.NoticeType;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import bf.jobkibar.reference.application.PublicOrganizationResponse;
import bf.jobkibar.reference.application.PublicReferenceResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Avis complet pour le public : contenu original et source, sans donnée d'administration.
 *
 * @param translation traduction relue par un administrateur ; nulle s'il n'y en a pas
 */
public record PublicNoticeDetail(
        UUID id, String title, String description, NoticeLanguage language, PublicOrganizationResponse organization,
        PublicReferenceResponse country, PublicReferenceResponse category, NoticeType type, String locality,
        String educationLevel, Integer positionCount, LocalDate publicationDate, LocalDate deadline,
        Instant publishedAt, String sourceName, String sourceUrl, String applicationUrl,
        List<DocumentResponse> documents, VerifiedTranslation translation) {

    static PublicNoticeDetail of(RecruitmentNotice notice, List<DocumentResponse> documents,
            VerifiedTranslation translation) {
        return new PublicNoticeDetail(notice.getId(), notice.getTitle(), notice.getDescription(),
                notice.getLanguage(), PublicOrganizationResponse.of(notice.getOrganization()),
                PublicReferenceResponse.of(notice.getCountry()), PublicReferenceResponse.of(notice.getCategory()),
                notice.getType(), notice.getLocality(), notice.getEducationLevel(), notice.getPositionCount(),
                notice.getPublicationDate(), notice.getDeadline(), notice.getPublishedAt(),
                notice.getSource().getName(), notice.getSourceUrl(), notice.getApplicationUrl(), documents,
                translation);
    }
}
