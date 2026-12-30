package bf.jobkibar.payment.infrastructure;

import bf.jobkibar.payment.domain.Deposit;
import bf.jobkibar.payment.domain.DepositStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DepositRepository extends JpaRepository<Deposit, UUID> {

    Optional<Deposit> findByPaymentId(UUID paymentId);

    List<Deposit> findByPaymentIdIn(Collection<UUID> paymentIds);

    boolean existsByTransactionKeyAndStatusIn(String transactionKey, Collection<DepositStatus> statuses);

    /** Références des dépôts jamais déclarés, commencés avant cette date. */
    @Query("select p.reference from Payment p, Deposit d where d.paymentId = p.id "
            + "and d.status = DepositStatus.ATTENDU and p.status = PaymentStatus.EN_ATTENTE and p.createdAt < :before "
            + "order by p.createdAt")
    List<String> findForgotten(Instant before, Limit limit);

    @Query("select max(d.decidedAt) from Payment p, Deposit d where d.paymentId = p.id and p.userId = :userId "
            + "and d.status = DepositStatus.REFUSE")
    Optional<Instant> findLastRefusal(UUID userId);
}
