package bf.jobkibar.reference.infrastructure;

import bf.jobkibar.reference.domain.Category;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    Page<Category> findByActiveTrue(Pageable pageable);

    Optional<Category> findByCode(String code);

    boolean existsByCode(String code);
}
