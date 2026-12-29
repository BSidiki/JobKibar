package bf.jobkibar.advertising.infrastructure;

import bf.jobkibar.advertising.domain.Advertiser;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface AdvertiserRepository extends JpaRepository<Advertiser, UUID>, JpaSpecificationExecutor<Advertiser> {

    @Query("select count(a) > 0 from Advertiser a where lower(a.name) = lower(:name)"
            + " and (:ignoredId is null or a.id <> :ignoredId)")
    boolean existsNamed(String name, UUID ignoredId);
}
