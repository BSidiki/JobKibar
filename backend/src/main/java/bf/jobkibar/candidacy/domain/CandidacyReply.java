package bf.jobkibar.candidacy.domain;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Message reçu de l'organisme et noté par le candidat.
 *
 * @param message ce qu'il faut en retenir, facultatif
 */
public record CandidacyReply(@NotNull ReplyKind kind, @NotNull LocalDate receivedOn, @Size(max = 1000) String message) {
}
