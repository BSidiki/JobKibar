package bf.jobkibar.subscription.application;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * @param price francs CFA, sans centimes
 */
public record PlanRequest(
        @NotBlank @Size(max = 80) String nameFr,
        @NotBlank @Size(max = 80) String nameEn,
        @NotNull @Min(1) @Max(730) Integer durationDays,
        @NotNull @Min(100) @Max(1_000_000)
        @Digits(integer = 7, fraction = 0, message = "doit être un nombre entier de francs CFA") BigDecimal price,
        @NotNull Boolean active) {
}
