package bf.jobkibar.reference.infrastructure;

import bf.jobkibar.reference.domain.Country;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CountryRepository extends JpaRepository<Country, UUID> {

    Page<Country> findByActiveTrue(Pageable pageable);

    Optional<Country> findByCode(String code);

    boolean existsByCode(String code);
}
