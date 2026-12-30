package bf.jobkibar.payment.application;

/**
 * Ce que la personne déclare après son dépôt.
 *
 * @param proof capture JPEG de la confirmation de l'opérateur
 */
public record DepositDeclaration(String senderPhone, String transactionId, byte[] proof) {

    /** Masque les données personnelles. */
    @Override
    public String toString() {
        return "DepositDeclaration[]";
    }
}
