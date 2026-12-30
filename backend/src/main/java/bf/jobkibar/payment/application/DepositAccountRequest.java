package bf.jobkibar.payment.application;

import bf.jobkibar.payment.domain.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param number     numéro de téléphone ou code marchand, tel que la personne doit le saisir
 * @param holderName nom que l'opérateur affiche avant de confirmer le dépôt
 */
public record DepositAccountRequest(
        @NotBlank @Size(max = 2) String countryCode,
        @NotNull PaymentMethod method,
        @NotBlank @Size(max = 30)
        @Pattern(regexp = "\\s*|[0-9+*# .-]*[0-9][0-9+*# .-]*", message = "Chiffres, espaces et signes + * # . - seulement.")
        String number,
        @NotBlank @Size(max = 100) String holderName,
        @NotNull Boolean active) {
}
