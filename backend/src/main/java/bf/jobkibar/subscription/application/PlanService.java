package bf.jobkibar.subscription.application;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.payment.application.PaymentService;
import bf.jobkibar.subscription.domain.PremiumPlan;
import bf.jobkibar.subscription.infrastructure.PremiumPlanRepository;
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

    PlanService(PremiumPlanRepository plans, PaymentService payments) {
        this.plans = plans;
        this.payments = payments;
    }

    /** Formules que l'on peut acheter maintenant : aucune tant que le paiement n'est pas ouvert. */
    public Page<PlanResponse> onSale(Pageable pageable) {
        Pageable sorted = SortRules.restrict(pageable, SORTABLE);
        return payments.isOpen() ? plans.findByActiveTrue(sorted).map(PlanResponse::of) : Page.empty(sorted);
    }

    public boolean isAnyOnSale() {
        return payments.isOpen() && plans.existsByActiveTrue();
    }

    public Page<PlanResponse> list(Pageable pageable) {
        return plans.findAll(SortRules.restrict(pageable, SORTABLE)).map(PlanResponse::of);
    }

    @Transactional
    public PlanResponse create(PlanRequest request) {
        return PlanResponse.of(plans.saveAndFlush(new PremiumPlan(request.nameFr(), request.nameEn(),
                request.durationDays(), request.price(), request.active())));
    }

    @Transactional
    public PlanResponse update(UUID id, PlanRequest request) {
        PremiumPlan plan = plans.findById(id)
                .orElseThrow(() -> ApiException.notFound("Cette formule est introuvable."));
        plan.update(request.nameFr(), request.nameEn(), request.durationDays(), request.price(), request.active());
        return PlanResponse.of(plans.saveAndFlush(plan));
    }
}
