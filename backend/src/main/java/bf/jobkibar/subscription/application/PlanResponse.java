package bf.jobkibar.subscription.application;

import bf.jobkibar.payment.application.PaymentService;
import bf.jobkibar.subscription.domain.PremiumPlan;
import java.math.BigDecimal;
import java.util.UUID;

public record PlanResponse(UUID id, String nameFr, String nameEn, int durationDays, BigDecimal price, String currency,
        boolean active) {

    static PlanResponse of(PremiumPlan plan) {
        return new PlanResponse(plan.getId(), plan.getNameFr(), plan.getNameEn(), plan.getDurationDays(),
                plan.getPrice(), PaymentService.CURRENCY, plan.isActive());
    }
}
