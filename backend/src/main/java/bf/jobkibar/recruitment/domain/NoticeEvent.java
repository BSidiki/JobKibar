package bf.jobkibar.recruitment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Ligne de l'historique d'un avis : qui a fait quoi, et quand. Jamais modifiée. */
@Entity
@Table(name = "recruitment_notice_event")
public class NoticeEvent {

    public static final String CREATE = "CREATE";
    public static final String UPDATE = "UPDATE";
    public static final String EXPIRE = "EXPIRE";
    public static final String COLLECT = "COLLECT";
    public static final String IMPORT = "IMPORT";
    public static final String ADD_DOCUMENT = "ADD_DOCUMENT";
    public static final String REMOVE_DOCUMENT = "REMOVE_DOCUMENT";
    public static final String TRANSLATE = "TRANSLATE";
    public static final String VERIFY_TRANSLATION = "VERIFY_TRANSLATION";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "notice_id", nullable = false, updatable = false)
    private UUID noticeId;

    /** Nom d'une {@link NoticeAction}, ou l'une des constantes ci-dessus. */
    @Column(nullable = false, updatable = false)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", updatable = false)
    private NoticeStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, updatable = false)
    private NoticeStatus toStatus;

    @Column(updatable = false)
    private String comment;

    /** Absent pour une action automatique. */
    @Column(name = "actor_id", updatable = false)
    private UUID actorId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected NoticeEvent() {
    }

    public NoticeEvent(UUID noticeId, String action, NoticeStatus fromStatus, NoticeStatus toStatus,
            String comment, UUID actorId, Instant createdAt) {
        this.noticeId = noticeId;
        this.action = action;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.comment = comment;
        this.actorId = actorId;
        this.createdAt = createdAt;
    }

    public String getAction() {
        return action;
    }

    public NoticeStatus getFromStatus() {
        return fromStatus;
    }

    public NoticeStatus getToStatus() {
        return toStatus;
    }

    public String getComment() {
        return comment;
    }

    public UUID getActorId() {
        return actorId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
