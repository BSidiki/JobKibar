package bf.jobkibar.subscription.application;

import bf.jobkibar.payment.application.PaymentConfirmation;
import bf.jobkibar.subscription.domain.PremiumSubscription;
import bf.jobkibar.subscription.infrastructure.PremiumSubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Ouvre la période achetée. Un abonnement en cours est prolongé, pas remplacé. */
@Component
class PremiumActivation implements PaymentConfirmation {

    private static final Logger log = LoggerFactory.getLogger(PremiumActivation.class);

    private final PremiumSubscriptionRepository subscriptions;
    private final Clock clock;

    PremiumActivation(PremiumSubscriptionRepository subscriptions, Clock clock) {
        this.subscriptions = subscriptions;
        this.clock = clock;
    }

    @Override
    public void paid(UUID paymentId) {
        List<PremiumSubscription> purchases = subscriptions.lockAllOfBuyer(paymentId);
        if (purchases.isEmpty()) {
            log.error("Paiement {} confirmé après la suppression du compte : à rembourser.", paymentId);
            return;
        }
        Instant now = clock.instant();
        Instant start = purchases.stream().map(PremiumSubscription::getEndsAt).filter(Objects::nonNull)
                .filter(end -> end.isAfter(now)).max(Instant::compareTo).orElse(now);
        purchases.stream().filter(purchase -> purchase.getPaymentId().equals(paymentId)).findFirst().orElseThrow()
                .activate(start);
    }
}
