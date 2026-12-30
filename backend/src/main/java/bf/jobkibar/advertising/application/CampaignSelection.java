package bf.jobkibar.advertising.application;

import java.util.List;

/**
 * Campagnes à afficher, dans cet ordre.
 *
 * @param networkAds vrai si l'application peut remplir les places libres avec les annonces d'une régie
 */
public record CampaignSelection(List<PublicCampaign> campaigns, boolean networkAds) {

    /** Publicités coupées dans les paramètres, ou abonné Premium. */
    static final CampaignSelection NONE = new CampaignSelection(List.of(), false);
}
