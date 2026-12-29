package bf.jobkibar.identity.infrastructure;

import bf.jobkibar.identity.domain.EmailCode;
import bf.jobkibar.identity.domain.EmailCodePurpose;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailCodeRepository extends JpaRepository<EmailCode, UUID> {

    Optional<EmailCode> findByUserIdAndPurpose(UUID userId, EmailCodePurpose purpose);
}
