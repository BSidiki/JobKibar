package bf.jobkibar.subscription.infrastructure;

import bf.jobkibar.subscription.domain.PremiumPlan;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PremiumPlanRepository extends JpaRepository<PremiumPlan, UUID> {

    Page<PremiumPlan> findByActiveTrue(Pageable pageable);

    boolean existsByActiveTrue();
}
