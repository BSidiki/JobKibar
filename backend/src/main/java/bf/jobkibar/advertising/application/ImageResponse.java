package bf.jobkibar.advertising.application;

import bf.jobkibar.advertising.domain.CampaignImage;
import java.util.UUID;

/** @param size en octets */
public record ImageResponse(UUID id, int size, int width, int height) {

    static ImageResponse of(CampaignImage image) {
        return image == null ? null : new ImageResponse(image.id(), image.size(), image.width(), image.height());
    }
}
