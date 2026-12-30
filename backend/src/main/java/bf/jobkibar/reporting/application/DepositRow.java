package bf.jobkibar.reporting.application;

import bf.jobkibar.payment.domain.DepositStatus;
import bf.jobkibar.payment.domain.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Dépôt déclaré par un candidat, à comparer au relevé de l'opérateur.
 *
 * @param accountNumber numéro de JobKibar montré à la personne
 * @param declarations  nombre de déclarations : au-delà de 1, la personne a corrigé après un refus
 * @param senderPhone   {@code null}, comme le nom et l'adresse, si le compte est supprimé
 * @param decidedBy     administrateur qui a validé ou refusé
 */
public record DepositRow(UUID id, String reference, DepositStatus status, PaymentMethod method, BigDecimal amount,
        String plan, String accountNumber, String transactionId, int declarations, Instant declaredAt,
        String senderPhone, boolean hasProof, String buyerName, String buyerEmail, String decidedBy, Instant decidedAt,
        String refusalReason) {
}
