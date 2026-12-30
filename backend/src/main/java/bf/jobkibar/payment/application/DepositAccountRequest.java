package bf.jobkibar.payment.application;

import bf.jobkibar.payment.domain.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param number     numéro de téléphone ou code marchand, tel que la personne doit le saisir
 * @param holderName nom que l'opérateur affiche avant de confirmer le dépôt
 * @param ussdCode   code à composer, où {@code {montant}} est remplacé par le prix ; vide pour un opérateur sans code, comme Wave
 */
public record DepositAccountRequest(
        @NotBlank @Size(max = 2) String countryCode,
        @NotNull PaymentMethod method,
        @NotBlank @Size(max = 30)
        @Pattern(regexp = "\\s*|[0-9+*# .-]*[0-9][0-9+*# .-]*", message = "Chiffres, espaces et signes + * # . - seulement.")
        String number,
        @NotBlank @Size(max = 100) String holderName,
        @Size(max = 45)
        @Pattern(regexp = "\\s*|\\s*[*#][0-9*#]*(\\{montant}[0-9*#]*)?#\\s*",
                message = "Chiffres, * et # seulement, avec {montant} à la place du prix. Exemple : *144*2*1*{montant}#.")
        String ussdCode,
        @NotNull Boolean active) {
}
