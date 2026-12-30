package bf.jobkibar.subscription.application;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.payment.application.DepositAccountService;
import bf.jobkibar.payment.application.PaymentService;
import bf.jobkibar.subscription.domain.PremiumPlan;
import bf.jobkibar.subscription.infrastructure.PremiumPlanRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Formules Premium. Une formule ne se supprime pas : on la retire de la vente. */
@Service
@Transactional(readOnly = true)
public class PlanService {

    private static final Set<String> SORTABLE = Set.of("price", "durationDays", "nameFr", "createdAt");

    private final PremiumPlanRepository plans;
    private final PaymentService payments;
    private final DepositAccountService deposits;
    private final AuditTrail audit;

    PlanService(PremiumPlanRepository plans, PaymentService payments, DepositAccountService deposits,
            AuditTrail audit) {
        this.plans = plans;
        this.payments = payments;
        this.deposits = deposits;
        this.audit = audit;
    }

    /** Formules que l'on peut acheter maintenant : aucune tant que le paiement n'est pas ouvert. */
    public Page<PlanResponse> onSale(Pageable pageable) {
        Pageable sorted = SortRules.restrict(pageable, SORTABLE);
        return canPay() ? plans.findByActiveTrue(sorted).map(PlanResponse::of) : Page.empty(sorted);
    }

    public boolean isAnyOnSale() {
        return canPay() && plans.existsByActiveTrue();
    }

    /** En ligne, ou par dépôt sur au moins un numéro. */
    private boolean canPay() {
        return payments.isOpen() || deposits.isAnyOpen();
    }

    public Page<PlanResponse> list(Pageable pageable) {
        return plans.findAll(SortRules.restrict(pageable, SORTABLE)).map(PlanResponse::of);
    }

    @Transactional
    public PlanResponse create(PlanRequest request, UUID actorId) {
        PremiumPlan created = plans.saveAndFlush(new PremiumPlan(request.nameFr(), request.nameEn(),
                request.durationDays(), request.price(), request.active()));
        audit.created(AuditSubject.PLAN, created.getId(), created.getNameFr(), valuesOf(created), actorId);
        return PlanResponse.of(created);
    }

    @Transactional
    public PlanResponse update(UUID id, PlanRequest request, UUID actorId) {
        PremiumPlan plan = plans.findById(id)
                .orElseThrow(() -> ApiException.notFound("Cette formule est introuvable."));
        Map<String, String> before = valuesOf(plan);
        plan.update(request.nameFr(), request.nameEn(), request.durationDays(), request.price(), request.active());
        plans.saveAndFlush(plan);
        audit.updated(AuditSubject.PLAN, id, plan.getNameFr(), before, valuesOf(plan), actorId);
        return PlanResponse.of(plan);
    }

    /** Valeurs suivies par le journal, par libellé. */
    private static Map<String, String> valuesOf(PremiumPlan plan) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Nom français", plan.getNameFr());
        values.put("Nom anglais", plan.getNameEn());
        values.put("Durée (jours)", String.valueOf(plan.getDurationDays()));
        values.put("Prix (FCFA)", plan.getPrice().toBigInteger().toString());
        values.put("En vente", plan.isActive() ? "oui" : "non");
        return values;
    }
}
