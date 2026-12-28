package bf.jobkibar.identity.infrastructure;

import bf.jobkibar.identity.domain.AppRole;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AppRoleRepository extends JpaRepository<AppRole, UUID> {

    Optional<AppRole> findByCode(String code);

    List<AppRole> findByCodeIn(Collection<String> codes);

    /** Sert de verrou commun aux opérations qui peuvent retirer ce rôle à quelqu'un. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from AppRole r where r.code = :code")
    Optional<AppRole> findAndLock(String code);
}
