package bf.jobkibar.advertising.infrastructure;

import bf.jobkibar.advertising.domain.Campaign;
import bf.jobkibar.advertising.domain.Placement;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface CampaignRepository extends JpaRepository<Campaign, UUID>, JpaSpecificationExecutor<Campaign> {

    @Override
    @EntityGraph(attributePaths = "advertiser")
    Page<Campaign> findAll(Specification<Campaign> filter, Pageable pageable);

    @Query("select c from Campaign c where c.id = :id and c.status = CampaignStatus.ACTIVE"
            + " and :today between c.startDate and c.endDate")
    Optional<Campaign> findRunning(UUID id, LocalDate today);

    @Query("select c from Campaign c join fetch c.advertiser where c.status = CampaignStatus.ACTIVE"
            + " and :today between c.startDate and c.endDate and c.placement = :placement"
            + " and exists (select 1 from c.countries k where k.code in :countries)")
    List<Campaign> findRunning(Placement placement, Set<String> countries, LocalDate today);

    /** Dans tous les pays. */
    @Query("select c from Campaign c join fetch c.advertiser where c.status = CampaignStatus.ACTIVE"
            + " and :today between c.startDate and c.endDate and c.placement = :placement")
    List<Campaign> findRunning(Placement placement, LocalDate today);
}
