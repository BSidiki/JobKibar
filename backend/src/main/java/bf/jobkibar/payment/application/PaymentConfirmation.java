package bf.jobkibar.payment.application;

import java.util.UUID;

/** Suite à donner à un paiement confirmé, fournie par le module qui vend. */
public interface PaymentConfirmation {

    /** Appelée une seule fois par paiement, dans la transaction qui le confirme : un échec annule la confirmation. */
    void paid(UUID paymentId);
}
