package bf.jobkibar.common.audit;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.persistence.CommonSpecifications;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consultation du journal des actions. */
@Service
@Transactional(readOnly = true)
public class AuditLogService {

    private static final Set<String> SORTABLE = Set.of("createdAt");

    private final AuditLogRepository entries;

    AuditLogService(AuditLogRepository entries) {
        this.entries = entries;
    }

    /** Un critère absent ne restreint pas le résultat. Les deux jours, en UTC, sont inclus. */
    public Page<AuditLogResponse> search(
            String text, List<AuditSubject> types, UUID actorId, LocalDate from, LocalDate to, Pageable pageable) {
        Specification<AuditLogEntry> filter =
                CommonSpecifications.containsText(text, "subjectLabel", "detail", "actorName");
        if (types != null && !types.isEmpty()) {
            filter = filter.and((root, query, cb) -> root.get("subjectType").in(types));
        }
        if (actorId != null) {
            filter = filter.and((root, query, cb) -> cb.equal(root.get("actorId"), actorId));
        }
        if (from != null) {
            filter = filter.and((root, query, cb) -> cb.greaterThanOrEqualTo(
                    root.get("createdAt"), from.atStartOfDay(ZoneOffset.UTC).toInstant()));
        }
        if (to != null) {
            filter = filter.and((root, query, cb) -> cb.lessThan(
                    root.get("createdAt"), to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()));
        }
        return entries.findAll(filter, SortRules.restrict(pageable, SORTABLE)).map(AuditLogEntry::toResponse);
    }
}
