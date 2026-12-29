package bf.jobkibar.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Suivi des alertes d'un candidat. Lecture seule : les changements passent par des requêtes. */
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

    /** Dernière ouverture des nouveautés dans l'application. */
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

    public Instant getNewsSeenAt() {
        return newsSeenAt;
    }

    public UUID getUnsubscribeKey() {
        return unsubscribeKey;
    }
}
