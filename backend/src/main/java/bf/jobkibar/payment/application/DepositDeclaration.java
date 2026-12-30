package bf.jobkibar.payment.application;

/**
 * Ce que la personne déclare après son dépôt.
 *
 * @param proof capture facultative ; vide ou {@code null} sans capture
 */
public record DepositDeclaration(String senderPhone, String transactionId, byte[] proof) {

    /** Masque les données personnelles. */
    @Override
    public String toString() {
        return "DepositDeclaration[]";
    }
}
