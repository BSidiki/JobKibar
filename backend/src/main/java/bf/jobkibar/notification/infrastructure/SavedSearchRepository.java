package bf.jobkibar.notification.infrastructure;

import bf.jobkibar.notification.domain.SavedSearch;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SavedSearchRepository extends JpaRepository<SavedSearch, UUID> {

    @EntityGraph(attributePaths = "organization")
    Page<SavedSearch> findByUserId(UUID userId, Pageable pageable);

    Optional<SavedSearch> findByIdAndUserId(UUID id, UUID userId);

    long countByUserId(UUID userId);

    @EntityGraph(attributePaths = "organization")
    List<SavedSearch> findByUserIdAndAlertSinceNotNullOrderByCreatedAt(UUID userId);

    @Modifying
    @Query("delete from SavedSearch s where s.id = :id and s.userId = :userId")
    void remove(UUID id, UUID userId);

    /** Coupe toutes les alertes du destinataire désigné par cette clé. Sans effet si la clé est inconnue. */
    @Modifying
    @Query("update SavedSearch s set s.alertSince = null where s.userId = "
            + "(select r.userId from AlertRecipient r where r.unsubscribeKey = :key)")
    void disableAlerts(UUID key);

    /** Sans effet si l'alerte a été coupée entre-temps. */
    @Modifying
    @Query("update SavedSearch s set s.alertSince = :since where s.id = :id and s.alertSince < :since")
    void advanceAlert(UUID id, Instant since);
}
