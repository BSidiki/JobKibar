package bf.jobkibar.recruitment.infrastructure;

import bf.jobkibar.recruitment.domain.NoticeEvent;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoticeEventRepository extends JpaRepository<NoticeEvent, UUID> {

    Page<NoticeEvent> findByNoticeId(UUID noticeId, Pageable pageable);
}
