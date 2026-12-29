package bf.jobkibar.payment.application;

import java.math.BigDecimal;

/** Transaction telle que le prestataire la décrit. Tout sauf l'état peut manquer tant que rien n'est payé. */
public record Transaction(State state, String reference, BigDecimal amount, String currency) {

    public enum State {
        PENDING, PAID, FAILED
    }

    /** Vrai si la somme versée est exactement celle demandée, pour ce paiement et pas un autre. */
    boolean matches(PaymentOrder order) {
        return order.reference().equals(reference) && order.currency().equals(currency)
                && amount != null && order.amount().compareTo(amount) == 0;
    }
}
