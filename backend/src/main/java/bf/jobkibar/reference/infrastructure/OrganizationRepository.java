package bf.jobkibar.reference.infrastructure;

import bf.jobkibar.reference.domain.Organization;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface OrganizationRepository
        extends JpaRepository<Organization, UUID>, JpaSpecificationExecutor<Organization> {

    @Override
    @EntityGraph(attributePaths = "country")
    Page<Organization> findAll(Specification<Organization> spec, Pageable pageable);

    /** Même règle que l'index unique {@code uk_organization_name_country}, en ignorant l'organisme modifié. */
    @Query("""
            select count(o) > 0 from Organization o
            where lower(o.name) = lower(:name)
              and o.country.id is not distinct from :countryId
              and o.id is distinct from :ignoredId
            """)
    boolean existsDuplicate(String name, UUID countryId, UUID ignoredId);

    /** Organismes actifs portant exactement ce nom ou ce sigle, sans tenir compte de la casse ni des accents. */
    @Query("""
            select o from Organization o
            where o.active
              and function('normalize_search', :name) in (
                  function('normalize_search', o.name), function('normalize_search', o.acronym))
            """)
    List<Organization> findActiveNamed(String name);
}
