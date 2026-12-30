package bf.jobkibar.payment.application;

import bf.jobkibar.payment.domain.DepositAccount;
import bf.jobkibar.payment.domain.PaymentMethod;
import java.util.UUID;

/** Dépôt possible, montré avant la connexion. Le numéro n'est donné qu'une fois l'achat commencé. */
public record DepositOption(UUID accountId, PaymentMethod method, String countryCode, String countryFr, String countryEn) {

    static DepositOption of(DepositAccount account) {
        return new DepositOption(account.getId(), account.getMethod(), account.getCountry().getCode(),
                account.getCountry().getNameFr(), account.getCountry().getNameEn());
    }
}
