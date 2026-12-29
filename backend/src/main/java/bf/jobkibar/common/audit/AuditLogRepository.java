package bf.jobkibar.common.audit;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

/** Lecture seule. */
interface AuditLogRepository extends Repository<AuditLogEntry, UUID>, JpaSpecificationExecutor<AuditLogEntry> {
}
