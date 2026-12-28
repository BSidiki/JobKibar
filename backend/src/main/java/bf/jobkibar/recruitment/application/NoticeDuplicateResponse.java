package bf.jobkibar.recruitment.application;

import bf.jobkibar.recruitment.domain.NoticeStatus;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Avis qui décrit peut-être la même offre : à comparer par un administrateur.
 *
 * @param organizationName organisme de l'avis ou, à défaut, nom écrit par la source collectée
 */
public record NoticeDuplicateResponse(
        UUID id, String title, NoticeStatus status, String organizationName, String sourceName, LocalDate deadline) {

    static NoticeDuplicateResponse of(RecruitmentNotice notice) {
        var organization = notice.getOrganization();
        var collected = notice.getCollected();
        var source = notice.getSource();
        String writtenName = collected == null ? null : collected.organizationName();
        return new NoticeDuplicateResponse(notice.getId(), notice.getTitle(), notice.getStatus(),
                organization == null ? writtenName : organization.getName(),
                source == null ? null : source.getName(), notice.getDeadline());
    }
}
