package bf.jobkibar.identity.infrastructure;

import bf.jobkibar.identity.domain.AppUser;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    @EntityGraph(attributePaths = "roles")
    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRolesCode(String roleCode);
}
