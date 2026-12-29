package bf.jobkibar.subscription.application;

import java.time.Instant;

/**
 * @param until  fin de l'abonnement ; {@code null} sans abonnement en cours
 * @param onSale vrai si au moins une formule peut être achetée sur le site
 */
public record PremiumStatusResponse(boolean active, Instant until, boolean onSale) {
}
