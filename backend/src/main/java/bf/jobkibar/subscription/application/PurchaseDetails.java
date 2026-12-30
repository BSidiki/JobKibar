package bf.jobkibar.subscription.application;

import bf.jobkibar.payment.application.DepositDetails;
import bf.jobkibar.payment.domain.Payment;
import bf.jobkibar.payment.domain.PaymentMethod;
import bf.jobkibar.payment.domain.PaymentStatus;
import bf.jobkibar.subscription.domain.PremiumPlan;
import bf.jobkibar.subscription.domain.PremiumSubscription;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Un achat, tel que l'acheteur le revoit.
 *
 * @param method   {@code null} pour un paiement antérieur au choix du moyen
 * @param startsAt début de la période achetée ; {@code null}, comme {@code endsAt}, avant la confirmation
 * @param deposit  dépôt à faire ou à vérifier ; {@code null} pour un paiement en ligne
 */
public record PurchaseDetails(String reference, PaymentStatus status, BigDecimal amount, String currency,
        PaymentMethod method, String planFr, String planEn, Instant createdAt, Instant startsAt, Instant endsAt,
        DepositDetails deposit) {

    static PurchaseDetails of(Payment payment, PremiumSubscription period, PremiumPlan plan, DepositDetails deposit) {
        return new PurchaseDetails(payment.getReference(), payment.getStatus(), payment.getAmount(),
                payment.getCurrency(), payment.getMethod(), plan.getNameFr(), plan.getNameEn(), payment.getCreatedAt(),
                period.getStartsAt(), period.getEndsAt(), deposit);
    }
}
