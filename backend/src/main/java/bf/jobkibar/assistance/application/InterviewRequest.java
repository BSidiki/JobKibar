package bf.jobkibar.assistance.application;

import bf.jobkibar.recruitment.domain.NoticeLanguage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Entretien à simuler.
 *
 * @param noticeId offre visée, facultative. Un entretien a souvent lieu après la fin de la publication : si l'avis n'est plus
 *                 public, le poste seul sert
 * @param jobTitle poste préparé
 * @param cv       parcours du candidat en texte, sans nom ni coordonnées ; facultatif
 */
public record InterviewRequest(UUID noticeId, @NotBlank @Size(max = 300) String jobTitle, @NotNull NoticeLanguage language,
        @Size(max = 12_000) String cv) {

    /** Masque les textes du candidat : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "InterviewRequest[noticeId=" + noticeId + ", language=" + language + "]";
    }
}
