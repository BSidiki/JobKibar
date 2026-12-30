package bf.jobkibar.candidacy.application;

import bf.jobkibar.candidacy.domain.CandidacyReply;
import bf.jobkibar.candidacy.domain.CandidacyStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Étape atteinte par une candidature.
 *
 * @param date           jour de cette étape ; obligatoire, sauf pour une candidature pas encore envoyée
 * @param note           aide-mémoire personnel, facultatif
 * @param interviewTime  heure de l'entretien ; ignorée pour une autre étape
 * @param interviewPlace lieu, numéro ou lien de l'entretien ; ignoré pour une autre étape
 * @param replies        tous les messages reçus ; nul pour ne pas y toucher
 */
public record CandidacyRequest(@NotNull CandidacyStatus status, LocalDate date, @Size(max = 1000) String note,
        LocalTime interviewTime, @Size(max = 300) String interviewPlace,
        @Size(max = 20) List<@NotNull @Valid CandidacyReply> replies) {
}
