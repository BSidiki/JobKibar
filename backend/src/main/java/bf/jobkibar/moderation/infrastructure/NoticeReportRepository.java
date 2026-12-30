package bf.jobkibar.moderation.infrastructure;

import bf.jobkibar.moderation.domain.NoticeReport;
import bf.jobkibar.moderation.domain.ReportStatus;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface NoticeReportRepository
        extends JpaRepository<NoticeReport, UUID>, JpaSpecificationExecutor<NoticeReport> {

    @Override
    @EntityGraph(attributePaths = "notice")
    Page<NoticeReport> findAll(Specification<NoticeReport> spec, Pageable pageable);

    long countByStatus(ReportStatus status);

    long countByNoticeIdAndStatus(UUID noticeId, ReportStatus status);
}
