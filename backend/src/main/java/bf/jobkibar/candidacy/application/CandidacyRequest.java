package bf.jobkibar.candidacy.application;

import bf.jobkibar.candidacy.domain.CandidacyStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Étape atteinte par une candidature.
 *
 * @param date jour de cette étape ; obligatoire, sauf pour une candidature pas encore envoyée
 * @param note aide-mémoire personnel, facultatif
 */
public record CandidacyRequest(@NotNull CandidacyStatus status, LocalDate date, @Size(max = 1000) String note) {
}
