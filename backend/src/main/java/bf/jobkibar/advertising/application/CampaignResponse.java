package bf.jobkibar.advertising.application;

import bf.jobkibar.advertising.domain.Campaign;
import bf.jobkibar.advertising.domain.CampaignState;
import bf.jobkibar.advertising.domain.Placement;
import bf.jobkibar.advertising.infrastructure.CampaignCounters.Totals;
import bf.jobkibar.reference.domain.Country;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** @param views affichages depuis le début de la campagne */
public record CampaignResponse(UUID id, long version, CampaignState state, UUID advertiserId, String advertiserName,
        String name, Placement placement, List<String> countries, LocalDate startDate, LocalDate endDate,
        String titleFr, String textFr, String titleEn, String textEn, String targetUrl, BigDecimal price,
        ImageResponse image, long views, long clicks) {

    static CampaignResponse of(Campaign campaign, Totals totals, LocalDate today) {
        return new CampaignResponse(campaign.getId(), campaign.getVersion(), campaign.stateOn(today),
                campaign.getAdvertiser().getId(), campaign.getAdvertiser().getName(), campaign.getName(),
                campaign.getPlacement(), campaign.getCountries().stream().map(Country::getCode).sorted().toList(),
                campaign.getStartDate(), campaign.getEndDate(), campaign.getTitleFr(), campaign.getTextFr(),
                campaign.getTitleEn(), campaign.getTextEn(), campaign.getTargetUrl(), campaign.getPrice(),
                ImageResponse.of(campaign.getImage()), totals.views(), totals.clicks());
    }
}
