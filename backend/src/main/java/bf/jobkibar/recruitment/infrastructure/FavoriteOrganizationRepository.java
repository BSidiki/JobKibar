package bf.jobkibar.recruitment.infrastructure;

import bf.jobkibar.recruitment.domain.FavoriteOrganization;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FavoriteOrganizationRepository extends JpaRepository<FavoriteOrganization, UUID> {

    @EntityGraph(attributePaths = {"organization", "organization.country"})
    Page<FavoriteOrganization> findByUserId(UUID userId, Pageable pageable);

    @EntityGraph(attributePaths = "organization")
    List<FavoriteOrganization> findByUserId(UUID userId);

    @Query("select f.organization.id from FavoriteOrganization f where f.userId = :userId "
            + "order by f.createdAt desc, f.id")
    List<UUID> findOrganizationIds(UUID userId);

    long countByUserId(UUID userId);

    boolean existsByUserIdAndOrganizationId(UUID userId, UUID organizationId);

    /** Sans effet si l'organisme est déjà favori, même quand deux demandes arrivent ensemble. */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into favorite_organization (user_id, organization_id) values (:userId, :organizationId)
            on conflict (user_id, organization_id) do nothing
            """)
    void add(UUID userId, UUID organizationId);

    @Modifying
    @Query("delete from FavoriteOrganization f where f.userId = :userId and f.organization.id = :organizationId")
    void remove(UUID userId, UUID organizationId);
}
