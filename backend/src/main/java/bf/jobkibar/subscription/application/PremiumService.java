package bf.jobkibar.subscription.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.payment.application.PaymentResponse;
import bf.jobkibar.payment.application.PaymentService;
import bf.jobkibar.payment.domain.Payment;
import bf.jobkibar.subscription.domain.PremiumPlan;
import bf.jobkibar.subscription.domain.PremiumSubscription;
import bf.jobkibar.subscription.infrastructure.PremiumPlanRepository;
import bf.jobkibar.subscription.infrastructure.PremiumSubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Achat et état de l'abonnement d'un candidat. Un achat n'est jamais renouvelé automatiquement. */
@Service
public class PremiumService {

    private final PremiumPlanRepository plans;
    private final PremiumSubscriptionRepository subscriptions;
    private final PlanService catalogue;
    private final PaymentService payments;
    private final TransactionTemplate transaction;
    private final Clock clock;

    PremiumService(PremiumPlanRepository plans, PremiumSubscriptionRepository subscriptions, PlanService catalogue,
            PaymentService payments, TransactionTemplate transaction, Clock clock) {
        this.plans = plans;
        this.subscriptions = subscriptions;
        this.catalogue = catalogue;
        this.payments = payments;
        this.transaction = transaction;
        this.clock = clock;
    }

    public PremiumStatusResponse status(UUID userId) {
        Instant until = subscriptions.findEnd(userId, clock.instant()).orElse(null);
        return new PremiumStatusResponse(until != null, until, catalogue.isAnyOnSale());
    }

    /** L'appel au prestataire, qui peut durer plusieurs secondes, reste hors de la transaction. */
    public PurchaseResponse purchase(UUID userId, PurchaseRequest request) {
        Payment payment = transaction.execute(status -> {
            PremiumPlan plan = plans.findById(request.planId()).filter(PremiumPlan::isActive)
                    .orElseThrow(() -> ApiException.notFound("Cette formule n'est plus en vente."));
            if (plan.getPrice().compareTo(request.price()) != 0) {
                throw ApiException.conflict("Le prix de cette formule vient de changer. Actualisez la page.");
            }
            Payment created = payments.create(userId, plan.getPrice(), request.method());
            subscriptions.save(new PremiumSubscription(userId, plan, created.getId()));
            return created;
        });
        return new PurchaseResponse(payment.getReference(), payments.open(payment));
    }

    public PaymentResponse payment(UUID userId, String reference) {
        return payments.get(userId, reference);
    }
}
