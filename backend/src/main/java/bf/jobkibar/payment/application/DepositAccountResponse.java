package bf.jobkibar.payment.application;

import bf.jobkibar.payment.domain.DepositAccount;
import bf.jobkibar.payment.domain.PaymentMethod;
import java.time.Instant;
import java.util.UUID;

/** @param open vrai si les candidats peuvent s'en servir : numéro actif, pays couvert et opérateur autorisé */
public record DepositAccountResponse(UUID id, String countryCode, String countryName, PaymentMethod method, String number,
        String holderName, String ussdCode, boolean active, boolean open, Instant updatedAt) {

    static DepositAccountResponse of(DepositAccount account, boolean open) {
        return new DepositAccountResponse(account.getId(), account.getCountry().getCode(),
                account.getCountry().getNameFr(), account.getMethod(), account.getNumber(), account.getHolderName(),
                account.getUssdCode(), account.isActive(), open, account.getUpdatedAt());
    }
}
