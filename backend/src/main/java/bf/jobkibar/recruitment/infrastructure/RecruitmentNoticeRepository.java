package bf.jobkibar.recruitment.infrastructure;

import bf.jobkibar.recruitment.domain.NoticeStatus;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface RecruitmentNoticeRepository
        extends JpaRepository<RecruitmentNotice, UUID>, JpaSpecificationExecutor<RecruitmentNotice> {

    @Override
    @EntityGraph(attributePaths = {"organization", "country", "category", "source"})
    Page<RecruitmentNotice> findAll(Specification<RecruitmentNotice> spec, Pageable pageable);

    List<RecruitmentNotice> findByStatusAndDeadlineBefore(NoticeStatus status, LocalDate date);
}
