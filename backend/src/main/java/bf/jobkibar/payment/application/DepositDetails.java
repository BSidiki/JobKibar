package bf.jobkibar.payment.application;

import bf.jobkibar.payment.domain.Deposit;
import bf.jobkibar.payment.domain.DepositStatus;

/**
 * Dépôt, tel que l'acheteur le suit.
 *
 * @param accountNumber numéro où déposer
 * @param accountHolder nom que l'opérateur doit afficher
 * @param ussdCode      code à composer, montant compris ; {@code null} si l'opérateur n'en a pas
 * @param refusalReason {@code null} sauf après un refus
 */
public record DepositDetails(DepositStatus status, String accountNumber, String accountHolder, String ussdCode,
        String transactionId, String refusalReason) {

    static DepositDetails of(Deposit deposit) {
        return new DepositDetails(deposit.getStatus(), deposit.getAccountNumber(), deposit.getAccountHolder(),
                deposit.getUssdCode(), deposit.getTransactionId(), deposit.getRefusalReason());
    }
}
