package bf.jobkibar.advertising.infrastructure;

import bf.jobkibar.advertising.domain.Campaign;
import bf.jobkibar.advertising.domain.CampaignState;
import bf.jobkibar.advertising.domain.CampaignStatus;
import java.time.LocalDate;
import org.springframework.data.jpa.domain.Specification;

public final class CampaignSpecifications {

    private CampaignSpecifications() {
    }

    /** Même règle que {@link Campaign#stateOn}. */
    public static Specification<Campaign> isInState(CampaignState state, LocalDate today) {
        if (state == null) {
            return Specification.unrestricted();
        }
        return switch (state) {
            case BROUILLON -> hasStatus(CampaignStatus.BROUILLON);
            case TERMINEE -> Specification.not(hasStatus(CampaignStatus.BROUILLON)).and(endsBefore(today));
            case SUSPENDUE -> hasStatus(CampaignStatus.SUSPENDUE).and(Specification.not(endsBefore(today)));
            case PROGRAMMEE -> hasStatus(CampaignStatus.ACTIVE).and(startsAfter(today));
            case EN_COURS -> hasStatus(CampaignStatus.ACTIVE).and(Specification.not(startsAfter(today)))
                    .and(Specification.not(endsBefore(today)));
        };
    }

    private static Specification<Campaign> hasStatus(CampaignStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    private static Specification<Campaign> startsAfter(LocalDate day) {
        return (root, query, cb) -> cb.greaterThan(root.get("startDate"), day);
    }

    private static Specification<Campaign> endsBefore(LocalDate day) {
        return (root, query, cb) -> cb.lessThan(root.get("endDate"), day);
    }
}
