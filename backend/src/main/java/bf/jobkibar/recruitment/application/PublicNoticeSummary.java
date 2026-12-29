package bf.jobkibar.recruitment.application;

import bf.jobkibar.recruitment.domain.NoticeLanguage;
import bf.jobkibar.recruitment.domain.NoticeType;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import bf.jobkibar.reference.application.PublicOrganizationResponse;
import bf.jobkibar.reference.application.PublicReferenceResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Avis dans une liste publique. Une valeur nulle signifie « non communiqué par la source ».
 *
 * @param translation titre traduit et relu par un administrateur ; nul s'il n'y en a pas
 */
public record PublicNoticeSummary(
        UUID id, String title, NoticeLanguage language, PublicOrganizationResponse organization,
        PublicReferenceResponse country, PublicReferenceResponse category, NoticeType type, String locality,
        String educationLevel, Integer positionCount, LocalDate publicationDate, LocalDate deadline,
        Instant publishedAt, TranslatedTitle translation) {

    public record TranslatedTitle(NoticeLanguage language, String title) {
    }

    static PublicNoticeSummary of(RecruitmentNotice notice, VerifiedTranslation translation) {
        return new PublicNoticeSummary(notice.getId(), notice.getTitle(), notice.getLanguage(),
                PublicOrganizationResponse.of(notice.getOrganization()),
                PublicReferenceResponse.of(notice.getCountry()), PublicReferenceResponse.of(notice.getCategory()),
                notice.getType(), notice.getLocality(), notice.getEducationLevel(), notice.getPositionCount(),
                notice.getPublicationDate(), notice.getDeadline(), notice.getPublishedAt(),
                translation == null ? null : new TranslatedTitle(translation.language(), translation.title()));
    }
}
