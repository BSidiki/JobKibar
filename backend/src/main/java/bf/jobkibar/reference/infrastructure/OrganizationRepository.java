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

    /**
     * Organismes actifs au nom proche, ou dont le nom contient l'autre, ou de même sigle. Les plus proches d'abord.
     *
     * @param acronym vide s'il n'est pas connu
     */
    @Query(nativeQuery = true, value = """
            select o.* from organization o
            cross join lateral (select normalize_search(o.name) as name, normalize_search(:name) as cited) as compared
            cross join lateral (select greatest(similarity(compared.name, cited),
                case when strict_word_similarity(compared.name, cited) >= 0.9
                       or strict_word_similarity(cited, compared.name) >= 0.9
                       or normalize_search(o.acronym) = cited
                       or (:acronym <> '' and normalize_search(:acronym)
                           in (compared.name, normalize_search(o.acronym)))
                    then 0.9 else 0 end) as likeness) as measured
            where o.active and likeness >= 0.5
            order by likeness desc, o.name
            limit 5
            """)
    List<Organization> findActiveSimilar(String name, String acronym);
}
