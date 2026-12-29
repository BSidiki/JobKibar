package bf.jobkibar.subscription.application;

import bf.jobkibar.payment.domain.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/** @param price prix affiché à l'acheteur : s'il a changé depuis, l'achat est refusé */
public record PurchaseRequest(@NotNull UUID planId, @NotNull BigDecimal price, @NotNull PaymentMethod method) {
}
