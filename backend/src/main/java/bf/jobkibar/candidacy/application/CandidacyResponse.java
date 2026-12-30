package bf.jobkibar.candidacy.application;

import bf.jobkibar.candidacy.domain.Candidacy;
import bf.jobkibar.candidacy.domain.CandidacyReply;
import bf.jobkibar.candidacy.domain.CandidacyStatus;
import bf.jobkibar.recruitment.application.TrackedNotice;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Candidature suivie.
 *
 * @param open         vrai si l'avis est encore public : sa fiche peut s'ouvrir
 * @param deadline     date limite actuelle de l'avis ; nulle s'il n'en a pas ou s'il a été retiré
 * @param categoryCode catégorie de l'avis, pour proposer la fiche d'entretien de ce métier ; nulle s'il a été retiré
 * @param replies      messages reçus, du plus ancien au plus récent
 */
public record CandidacyResponse(UUID noticeId, String title, String organizationName, boolean open, LocalDate deadline,
        String categoryCode, CandidacyStatus status, LocalDate sentOn, LocalDate interviewOn,
        @JsonFormat(pattern = "HH:mm") LocalTime interviewTime, String interviewPlace, LocalDate answeredOn, String note,
        List<CandidacyReply> replies) {

    /** @param notice nul si l'avis a été retiré */
    static CandidacyResponse of(Candidacy candidacy, TrackedNotice notice) {
        return new CandidacyResponse(candidacy.getNoticeId(), candidacy.getTitle(), candidacy.getOrganizationName(),
                notice != null && notice.open(), notice == null ? null : notice.deadline(),
                notice == null ? null : notice.categoryCode(), candidacy.getStatus(), candidacy.getSentOn(),
                candidacy.getInterviewOn(), candidacy.getInterviewTime(), candidacy.getInterviewPlace(),
                candidacy.getAnsweredOn(), candidacy.getNote(), candidacy.getReplies());
    }
}
