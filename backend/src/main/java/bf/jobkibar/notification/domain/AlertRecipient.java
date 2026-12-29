package bf.jobkibar.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Suivi des alertes et des notifications d'un candidat. Lecture seule : les changements passent par des requêtes. */
@Entity
@Table(name = "alert_recipient")
public class AlertRecipient {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    /** Langue de l'application lors du dernier réglage : {@code fr} ou {@code en}. */
    @Column(nullable = false)
    private String language;

    @Column(name = "unsubscribe_key", nullable = false)
    private UUID unsubscribeKey;

    /** Dernier passage, qu'il y ait eu ou non de nouveaux avis. */
    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Column(name = "last_sent_at")
    private Instant lastSentAt;

    /** Rappeler qu'un avis favori se termine bientôt. */
    @Column(name = "deadline_reminders", nullable = false)
    private boolean deadlineReminders;

    /** Signaler la correction d'un avis favori. */
    @Column(name = "notice_updates", nullable = false)
    private boolean noticeUpdates;

    /** Dernière ouverture des notifications dans l'application. */
    @Column(name = "news_seen_at")
    private Instant newsSeenAt;

    protected AlertRecipient() {
    }

    public UUID getUserId() {
        return userId;
    }

    public String getLanguage() {
        return language;
    }

    public Instant getLastCheckedAt() {
        return lastCheckedAt;
    }

    public boolean isDeadlineReminders() {
        return deadlineReminders;
    }

    public boolean isNoticeUpdates() {
        return noticeUpdates;
    }

    public Instant getNewsSeenAt() {
        return newsSeenAt;
    }

    public UUID getUnsubscribeKey() {
        return unsubscribeKey;
    }
}
