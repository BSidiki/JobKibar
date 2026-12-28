package bf.jobkibar.identity.infrastructure;

import bf.jobkibar.identity.domain.UserEvent;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserEventRepository extends JpaRepository<UserEvent, UUID> {

    Page<UserEvent> findByUserId(UUID userId, Pageable pageable);
}
