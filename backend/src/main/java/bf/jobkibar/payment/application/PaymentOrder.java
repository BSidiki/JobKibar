package bf.jobkibar.payment.application;

import java.math.BigDecimal;

/** Ce que le prestataire doit savoir. Ni le nom ni l'adresse du candidat ne lui sont transmis. */
public record PaymentOrder(String reference, BigDecimal amount, String currency) {
}
