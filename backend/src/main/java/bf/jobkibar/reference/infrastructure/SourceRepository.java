package bf.jobkibar.reference.infrastructure;

import bf.jobkibar.reference.domain.Source;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SourceRepository extends JpaRepository<Source, UUID>, JpaSpecificationExecutor<Source> {

    @Override
    @EntityGraph(attributePaths = {"country", "organization"})
    Page<Source> findAll(Specification<Source> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"country", "organization"})
    Page<Source> findByActiveTrueAndCollectionAuthorizedTrue(Pageable pageable);

    List<Source> findByActiveTrue();

    Optional<Source> findByUrl(String url);
}
