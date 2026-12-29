package bf.jobkibar.advertising.application;

import java.util.List;

/** Campagnes à afficher, dans cet ordre. Vide pour un abonné Premium. */
public record CampaignSelection(List<PublicCampaign> campaigns) {
}
