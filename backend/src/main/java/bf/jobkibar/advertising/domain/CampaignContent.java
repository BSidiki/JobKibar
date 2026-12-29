package bf.jobkibar.advertising.domain;

import bf.jobkibar.reference.domain.Country;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

/** Valeurs saisies d'une campagne, déjà contrôlées. */
public record CampaignContent(Advertiser advertiser, String name, Placement placement, Set<Country> countries,
        LocalDate startDate, LocalDate endDate, String titleFr, String textFr, String titleEn, String textEn,
        String targetUrl, BigDecimal price) {
}
