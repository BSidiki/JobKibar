package bf.jobkibar.translation.infrastructure;

import bf.jobkibar.translation.domain.NoticeTranslation;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoticeTranslationRepository extends JpaRepository<NoticeTranslation, UUID> {

    Optional<NoticeTranslation> findByNoticeId(UUID noticeId);

    List<NoticeTranslation> findByNoticeIdInAndVerifiedAtIsNotNull(Collection<UUID> noticeIds);
}
