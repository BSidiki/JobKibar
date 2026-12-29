package bf.jobkibar.advertising.application;

import jakarta.validation.constraints.NotNull;

/**
 * @param active  vrai pour diffuser la campagne pendant sa période, faux pour la suspendre
 * @param version version relue de la campagne
 */
public record CampaignActivationRequest(@NotNull Boolean active, @NotNull Long version) {
}
