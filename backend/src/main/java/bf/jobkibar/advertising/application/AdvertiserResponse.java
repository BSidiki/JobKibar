package bf.jobkibar.advertising.application;

import bf.jobkibar.advertising.domain.Advertiser;
import java.util.UUID;

public record AdvertiserResponse(UUID id, String name, String contactName, String contactPhone, String contactEmail) {

    static AdvertiserResponse of(Advertiser advertiser) {
        return new AdvertiserResponse(advertiser.getId(), advertiser.getName(), advertiser.getContactName(),
                advertiser.getContactPhone(), advertiser.getContactEmail());
    }
}
