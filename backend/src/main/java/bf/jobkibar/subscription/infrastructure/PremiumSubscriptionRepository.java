package bf.jobkibar.subscription.infrastructure;

import bf.jobkibar.subscription.domain.PremiumSubscription;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PremiumSubscriptionRepository extends JpaRepository<PremiumSubscription, UUID> {

    /**
     * Tous les achats de l'acheteur de ce paiement, verrouillés dans le même ordre : deux paiements confirmés en même temps
     * donnent deux périodes qui se suivent. Vide si le compte a été supprimé.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from PremiumSubscription s where s.userId = "
            + "(select b.userId from PremiumSubscription b where b.paymentId = :paymentId) order by s.id")
    List<PremiumSubscription> lockAllOfBuyer(UUID paymentId);

    /** Fin de la dernière période, si elle n'est pas passée. Les périodes d'un candidat se suivent sans trou. */
    @Query("select max(s.endsAt) from PremiumSubscription s where s.userId = :userId and s.endsAt > :now")
    Optional<Instant> findEnd(UUID userId, Instant now);

    Optional<PremiumSubscription> findFirstByUserIdAndEndsAtNotNullOrderByEndsAtDesc(UUID userId);

    List<PremiumSubscription> findByPaymentIdIn(Collection<UUID> paymentIds);

    @Query("select distinct s.userId from PremiumSubscription s where s.userId in :userIds and s.endsAt > :now")
    Set<UUID> findPremium(Collection<UUID> userIds, Instant now);
}
