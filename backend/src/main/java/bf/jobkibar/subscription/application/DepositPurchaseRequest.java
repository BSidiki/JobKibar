package bf.jobkibar.subscription.application;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * @param price     prix affiché à l'acheteur : s'il a changé depuis, l'achat est refusé
 * @param accountId dépôt choisi dans la liste publique
 */
public record DepositPurchaseRequest(@NotNull UUID planId, @NotNull BigDecimal price, @NotNull UUID accountId) {
}
