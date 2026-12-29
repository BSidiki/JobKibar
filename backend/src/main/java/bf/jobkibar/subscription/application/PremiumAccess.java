package bf.jobkibar.subscription.application;

import bf.jobkibar.subscription.infrastructure.PremiumSubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dit aux autres modules qui est Premium. L'expiration est immédiate : elle se lit dans les dates, sans traitement. */
@Service
@Transactional(readOnly = true)
public class PremiumAccess {

    private final PremiumSubscriptionRepository subscriptions;
    private final Clock clock;

    PremiumAccess(PremiumSubscriptionRepository subscriptions, Clock clock) {
        this.subscriptions = subscriptions;
        this.clock = clock;
    }

    public boolean isPremium(UUID userId) {
        return subscriptions.findEnd(userId, clock.instant()).isPresent();
    }

    /** Ceux de ces candidats qui sont Premium. */
    public Set<UUID> premiumAmong(Collection<UUID> userIds) {
        return userIds.isEmpty() ? Set.of() : subscriptions.findPremium(userIds, clock.instant());
    }

    /** Dernier achat confirmé de ce candidat, même terminé. */
    public Optional<Period> latest(UUID userId) {
        return subscriptions.findFirstByUserIdAndEndsAtNotNullOrderByEndsAtDesc(userId)
                .map(purchase -> new Period(purchase.getUpdatedAt(), purchase.getEndsAt()));
    }

    /**
     * @param openedAt confirmation du paiement
     * @param until    fin de l'abonnement
     */
    public record Period(Instant openedAt, Instant until) {
    }
}
