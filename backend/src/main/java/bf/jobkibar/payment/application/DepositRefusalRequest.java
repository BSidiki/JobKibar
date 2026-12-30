package bf.jobkibar.payment.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param reason montré à l'acheteur */
public record DepositRefusalRequest(@NotBlank @Size(max = 300) String reason) {
}
