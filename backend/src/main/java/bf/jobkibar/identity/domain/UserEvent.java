package bf.jobkibar.identity.domain;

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

/** Ligne de l'historique d'un compte : qui a fait quoi, et quand. Jamais modifiée. */
@Entity
@Table(name = "app_user_event")
public class UserEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private UserAction action;

    @Column(updatable = false)
    private String detail;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private UUID actorId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected UserEvent() {
    }

    public UserEvent(UUID userId, UserAction action, String detail, UUID actorId, Instant createdAt) {
        this.userId = userId;
        this.action = action;
        this.detail = detail;
        this.actorId = actorId;
        this.createdAt = createdAt;
    }

    public UserAction getAction() {
        return action;
    }

    public String getDetail() {
        return detail;
    }

    public UUID getActorId() {
        return actorId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
