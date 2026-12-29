package bf.jobkibar.reporting.application;

import bf.jobkibar.payment.domain.PaymentMethod;
import bf.jobkibar.payment.domain.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Paiement d'un candidat, vu par l'administration commerciale.
 *
 * @param simulated fait avec le faux prestataire de développement : aucun argent n'a circulé
 * @param buyerName {@code null} si le candidat n'a pas donné son nom ou a supprimé son compte
 * @param buyerEmail {@code null} si le compte est supprimé
 */
public record PaymentRow(String reference, PaymentStatus status, PaymentMethod method, BigDecimal amount, String currency,
        boolean simulated, String plan, String buyerName, String buyerEmail, Instant createdAt, Instant confirmedAt) {
}
