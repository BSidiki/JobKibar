package bf.jobkibar.payment.infrastructure;

import bf.jobkibar.payment.domain.Payment;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByReference(String reference);

    Optional<Payment> findByReferenceAndUserId(String reference, UUID userId);

    Page<Payment> findByUserIdOrderByCreatedAtDescId(UUID userId, Pageable pageable);

    /** À appeler avant tout changement de statut : deux notifications simultanées passent l'une après l'autre. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.reference = :reference")
    Optional<Payment> lockByReference(String reference);

    @Query("select p.reference from Payment p, Deposit d where d.paymentId = p.id and d.id = :depositId")
    Optional<String> findReferenceOfDeposit(UUID depositId);

    long countByUserIdAndCreatedAtAfter(UUID userId, Instant since);

    /** Paiements en ligne à revérifier. Un dépôt attend une personne : aucun prestataire ne le connaît. */
    @Query("select p from Payment p where p.status = PaymentStatus.EN_ATTENTE and p.provider <> :deposit "
            + "order by p.lastCheckedAt asc nulls first, p.createdAt")
    List<Payment> findPending(String deposit, Limit limit);
}
