package bf.jobkibar.advertising.application;

import bf.jobkibar.advertising.domain.Advertiser;
import bf.jobkibar.advertising.domain.AdvertiserKind;
import java.time.Instant;
import java.util.UUID;

/**
 * @param campaigns toutes ses campagnes, brouillons compris
 * @param running celles qui s'affichent aujourd'hui
 */
public record AdvertiserResponse(UUID id, String name, String contactName, String contactPhone, String contactEmail,
        AdvertiserKind kind, String countryCode, long campaigns, long running, Instant createdAt) {

    static AdvertiserResponse of(Advertiser advertiser, long campaigns, long running) {
        return new AdvertiserResponse(advertiser.getId(), advertiser.getName(), advertiser.getContactName(),
                advertiser.getContactPhone(), advertiser.getContactEmail(), advertiser.getKind(),
                advertiser.getCountry() == null ? null : advertiser.getCountry().getCode(), campaigns, running,
                advertiser.getCreatedAt());
    }
}
