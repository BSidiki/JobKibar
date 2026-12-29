package bf.jobkibar.candidacy.application;

import bf.jobkibar.candidacy.domain.Candidacy;
import bf.jobkibar.candidacy.domain.CandidacyStatus;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Candidature suivie.
 *
 * @param open vrai si l'avis est encore public : sa fiche peut s'ouvrir
 */
public record CandidacyResponse(UUID noticeId, String title, String organizationName, boolean open,
        CandidacyStatus status, LocalDate sentOn, LocalDate interviewOn, LocalDate answeredOn, String note) {

    static CandidacyResponse of(Candidacy candidacy, boolean open) {
        return new CandidacyResponse(candidacy.getNoticeId(), candidacy.getTitle(), candidacy.getOrganizationName(),
                open, candidacy.getStatus(), candidacy.getSentOn(), candidacy.getInterviewOn(),
                candidacy.getAnsweredOn(), candidacy.getNote());
    }
}
