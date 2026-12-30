package bf.jobkibar.subscription.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.payment.application.DepositDeclaration;
import bf.jobkibar.payment.application.DepositDetails;
import bf.jobkibar.payment.application.DepositService;
import bf.jobkibar.payment.application.PaymentService;
import bf.jobkibar.payment.domain.Payment;
import bf.jobkibar.subscription.domain.PremiumPlan;
import bf.jobkibar.subscription.domain.PremiumSubscription;
import bf.jobkibar.subscription.infrastructure.PremiumPlanRepository;
import bf.jobkibar.subscription.infrastructure.PremiumSubscriptionRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Achat et état de l'abonnement d'un candidat. Un achat n'est jamais renouvelé automatiquement. */
@Service
public class PremiumService {

    private final PremiumPlanRepository plans;
    private final PremiumSubscriptionRepository subscriptions;
    private final PlanService catalogue;
    private final PaymentService payments;
    private final DepositService deposits;
    private final TransactionTemplate transaction;
    private final Clock clock;

    PremiumService(PremiumPlanRepository plans, PremiumSubscriptionRepository subscriptions, PlanService catalogue,
            PaymentService payments, DepositService deposits, TransactionTemplate transaction, Clock clock) {
        this.plans = plans;
        this.subscriptions = subscriptions;
        this.catalogue = catalogue;
        this.payments = payments;
        this.deposits = deposits;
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
            PremiumPlan plan = planAt(request.planId(), request.price());
            Payment created = payments.create(userId, plan.getPrice(), request.method());
            subscriptions.save(new PremiumSubscription(userId, plan, created.getId()));
            return created;
        });
        return new PurchaseResponse(payment.getReference(), payments.open(payment));
    }

    /** Commence un achat par dépôt direct. La réponse porte le numéro où envoyer l'argent. */
    @Transactional
    public PurchaseDetails deposit(UUID userId, DepositPurchaseRequest request) {
        PremiumPlan plan = planAt(request.planId(), request.price());
        Payment created = deposits.create(userId, plan.getPrice(), request.accountId());
        subscriptions.saveAndFlush(new PremiumSubscription(userId, plan, created.getId()));
        return purchase(userId, created.getReference());
    }

    /** Déclare la transaction d'un dépôt, ou corrige une déclaration refusée. */
    @Transactional
    public PurchaseDetails declare(UUID userId, String reference, DepositDeclaration declaration) {
        deposits.declare(userId, reference, declaration);
        return purchase(userId, reference);
    }

    private PremiumPlan planAt(UUID planId, BigDecimal price) {
        PremiumPlan plan = plans.findById(planId).filter(PremiumPlan::isActive)
                .orElseThrow(() -> ApiException.notFound("Cette formule n'est plus en vente."));
        if (plan.getPrice().compareTo(price) != 0) {
            throw ApiException.conflict("Le prix de cette formule vient de changer. Actualisez la page.");
        }
        return plan;
    }

    @Transactional(readOnly = true)
    public PurchaseDetails purchase(UUID userId, String reference) {
        return detail(new PageImpl<>(List.of(payments.get(userId, reference)))).getContent().getFirst();
    }

    @Transactional(readOnly = true)
    public Page<PurchaseDetails> purchases(UUID userId, Pageable pageable) {
        return detail(payments.history(userId, pageable));
    }

    /** Ajoute à chaque paiement la formule, la période achetée et le dépôt. */
    private Page<PurchaseDetails> detail(Page<Payment> page) {
        Map<UUID, PremiumSubscription> periods = subscriptions
                .findByPaymentIdIn(page.map(Payment::getId).getContent()).stream()
                .collect(Collectors.toMap(PremiumSubscription::getPaymentId, Function.identity()));
        Map<UUID, PremiumPlan> bought = plans
                .findAllById(periods.values().stream().map(PremiumSubscription::getPlanId).distinct().toList()).stream()
                .collect(Collectors.toMap(PremiumPlan::getId, Function.identity()));
        Map<UUID, DepositDetails> declared = deposits.detailsOf(page.map(Payment::getId).getContent());
        return page.map(payment -> {
            PremiumSubscription period = periods.get(payment.getId());
            return PurchaseDetails.of(payment, period, bought.get(period.getPlanId()),
                    declared.get(payment.getId()));
        });
    }
}
