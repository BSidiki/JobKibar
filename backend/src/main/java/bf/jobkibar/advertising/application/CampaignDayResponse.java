package bf.jobkibar.advertising.application;

import java.time.LocalDate;

public record CampaignDayResponse(LocalDate day, long views, long clicks) {
}
