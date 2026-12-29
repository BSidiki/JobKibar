package bf.jobkibar.common.audit;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        AuditSubject subjectType,
        @Schema(description = "Élément concerné ; pour un signalement, l'avis signalé") UUID subjectId,
        String subjectLabel,
        String action,
        @Schema(description = "Avis seulement") String fromStatus,
        @Schema(description = "Avis seulement") String toStatus,
        String detail,
        @Schema(description = "Absent pour une action automatique") UUID actorId,
        String actorName,
        Instant createdAt) {
}
