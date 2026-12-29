package bf.jobkibar.payment.application;

import bf.jobkibar.payment.domain.PaymentMethod;
import java.math.BigDecimal;

/**
 * Ce que le prestataire doit savoir. Ni le nom ni l'adresse du candidat ne lui sont transmis.
 *
 * @param method moyen choisi par l'acheteur ; nul pour un paiement antérieur à ce choix
 */
public record PaymentOrder(String reference, BigDecimal amount, String currency, PaymentMethod method) {
}
