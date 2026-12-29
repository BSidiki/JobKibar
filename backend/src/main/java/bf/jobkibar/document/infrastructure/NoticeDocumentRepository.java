package bf.jobkibar.document.infrastructure;

import bf.jobkibar.document.domain.NoticeDocument;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Un document retiré n'est jamais renvoyé. */
public interface NoticeDocumentRepository extends JpaRepository<NoticeDocument, UUID> {

    /** L'avis d'origine d'abord : son type précède l'autre dans l'ordre alphabétique. */
    List<NoticeDocument> findByNoticeIdAndRemovedAtIsNullOrderByKindAscCreatedAtAsc(UUID noticeId);

    Optional<NoticeDocument> findByIdAndNoticeIdAndRemovedAtIsNull(UUID id, UUID noticeId);
}
