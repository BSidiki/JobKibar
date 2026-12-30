package bf.jobkibar.payment.infrastructure;

import bf.jobkibar.payment.domain.DepositAccount;
import bf.jobkibar.payment.domain.PaymentMethod;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DepositAccountRepository extends JpaRepository<DepositAccount, UUID> {

    @Query("select a from DepositAccount a join fetch a.country c order by c.nameFr, a.method, a.createdAt, a.id")
    List<DepositAccount> findAllSorted();

    @Query("select a from DepositAccount a join fetch a.country c where a.active and c.active "
            + "order by c.nameFr, a.method")
    List<DepositAccount> findOpen();

    boolean existsByCountryIdAndMethodAndActiveTrue(UUID countryId, PaymentMethod method);

    boolean existsByCountryIdAndMethodAndActiveTrueAndIdNot(UUID countryId, PaymentMethod method, UUID id);
}
