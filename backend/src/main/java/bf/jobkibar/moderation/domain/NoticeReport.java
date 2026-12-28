package bf.jobkibar.moderation.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** Signalement anonyme d'une information incorrecte. Il ne change jamais l'avis lui-même. */
@Entity
@Table(name = "notice_report")
public class NoticeReport extends AuditableEntity {

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "notice_id", nullable = false, updatable = false)
    private UUID noticeId;

    /** Lecture seule ; la colonne est écrite par {@link #noticeId}. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "notice_id", insertable = false, updatable = false)
    private RecruitmentNotice notice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private ReportReason reason;

    @Column(updatable = false)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReportStatus status = ReportStatus.A_TRAITER;

    @Column(name = "handled_by")
    private UUID handledBy;

    @Column(name = "handled_at")
    private Instant handledAt;

    private String comment;

    protected NoticeReport() {
    }

    public NoticeReport(UUID noticeId, ReportReason reason, String message) {
        this.noticeId = noticeId;
        this.reason = reason;
        this.message = message;
    }

    public void handle(ReportStatus outcome, String comment, UUID actorId, Instant now) {
        if (status != ReportStatus.A_TRAITER || outcome == ReportStatus.A_TRAITER) {
            throw new IllegalStateException("Passage impossible de " + status + " à " + outcome);
        }
        this.status = outcome;
        this.comment = comment;
        this.handledBy = actorId;
        this.handledAt = now;
    }

    public RecruitmentNotice getNotice() {
        return notice;
    }

    public ReportReason getReason() {
        return reason;
    }

    public String getMessage() {
        return message;
    }

    public ReportStatus getStatus() {
        return status;
    }

    public UUID getHandledBy() {
        return handledBy;
    }

    public Instant getHandledAt() {
        return handledAt;
    }

    public String getComment() {
        return comment;
    }
}
