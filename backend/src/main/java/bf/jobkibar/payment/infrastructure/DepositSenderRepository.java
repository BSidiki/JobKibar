package bf.jobkibar.payment.infrastructure;

import bf.jobkibar.payment.domain.DepositSender;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepositSenderRepository extends JpaRepository<DepositSender, UUID> {
}
