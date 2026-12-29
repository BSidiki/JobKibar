package bf.jobkibar.advertising.application;

import bf.jobkibar.advertising.domain.Campaign;
import java.util.UUID;

/**
 * Ce que l'application affiche, toujours sous la mention « Publicité ».
 *
 * @param titleEn absent, comme {@code textEn}, si l'annonceur n'a fourni que le français
 */
public record PublicCampaign(UUID id, String advertiserName, String titleFr, String textFr, String titleEn,
        String textEn, String targetUrl, ImageResponse image) {

    static PublicCampaign of(Campaign campaign) {
        return new PublicCampaign(campaign.getId(), campaign.getAdvertiser().getName(), campaign.getTitleFr(),
                campaign.getTextFr(), campaign.getTitleEn(), campaign.getTextEn(), campaign.getTargetUrl(),
                ImageResponse.of(campaign.getImage()));
    }
}
