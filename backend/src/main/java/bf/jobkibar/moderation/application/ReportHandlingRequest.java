package bf.jobkibar.moderation.application;

import bf.jobkibar.moderation.domain.ReportStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

/**
 * Traitement de signalements lus par l'administrateur.
 *
 * @param ids     signalements lus : ceux qui sont arrivés entre-temps restent à traiter
 * @param outcome CORRIGE ou SANS_SUITE
 * @param comment note facultative
 */
public record ReportHandlingRequest(
        @NotEmpty @Size(max = 100) Set<@NotNull UUID> ids,
        @NotNull ReportStatus outcome,
        @Size(max = 1000) String comment) {
}
