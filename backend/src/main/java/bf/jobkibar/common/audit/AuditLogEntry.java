package bf.jobkibar.common.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.Synchronize;

/** Ligne de la vue {@code audit_log}, qui réunit les historiques de tous les modules. */
@Entity
@Immutable
@Table(name = "audit_log")
@Synchronize({"audit_event", "recruitment_notice_event", "app_user_event", "notice_report"})
class AuditLogEntry {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type")
    private AuditSubject subjectType;

    @Column(name = "subject_id")
    private UUID subjectId;

    @Column(name = "subject_label")
    private String subjectLabel;

    private String action;

    @Column(name = "from_status")
    private String fromStatus;

    @Column(name = "to_status")
    private String toStatus;

    private String detail;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(name = "actor_name")
    private String actorName;

    @Column(name = "created_at")
    private Instant createdAt;

    protected AuditLogEntry() {
    }

    AuditLogResponse toResponse() {
        return new AuditLogResponse(id, subjectType, subjectId, subjectLabel, action, fromStatus, toStatus, detail,
                actorId, actorName, createdAt);
    }
}
