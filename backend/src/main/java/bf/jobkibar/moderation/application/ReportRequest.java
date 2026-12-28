package bf.jobkibar.moderation.application;

import bf.jobkibar.moderation.domain.ReportReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Signalement d'un visiteur.
 *
 * @param message explication en texte brut, obligatoire pour AUTRE
 */
public record ReportRequest(@NotNull ReportReason reason, @Size(max = 1000) String message) {
}
