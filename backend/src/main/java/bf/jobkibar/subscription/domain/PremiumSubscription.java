package bf.jobkibar.subscription.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Achat d'une période Premium. Sans dates tant que le paiement n'est pas confirmé. */
@Entity
@Table(name = "premium_subscription")
public class PremiumSubscription extends AuditableEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "plan_id", nullable = false, updatable = false)
    private UUID planId;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "duration_days", nullable = false, updatable = false)
    private int durationDays;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    protected PremiumSubscription() {
    }

    public PremiumSubscription(UUID userId, PremiumPlan plan, UUID paymentId) {
        this.userId = userId;
        this.planId = plan.getId();
        this.paymentId = paymentId;
        this.durationDays = plan.getDurationDays();
    }

    public void activate(Instant start) {
        if (startsAt != null) {
            throw new IllegalStateException("Période déjà ouverte");
        }
        this.startsAt = start;
        this.endsAt = start.plus(Duration.ofDays(durationDays));
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public UUID getPlanId() {
        return planId;
    }

    /** {@code null} tant que le paiement n'est pas confirmé. */
    public Instant getStartsAt() {
        return startsAt;
    }

    /** {@code null} tant que le paiement n'est pas confirmé. */
    public Instant getEndsAt() {
        return endsAt;
    }
}
