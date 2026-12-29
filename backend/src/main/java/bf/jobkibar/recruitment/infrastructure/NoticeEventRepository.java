package bf.jobkibar.recruitment.infrastructure;

import bf.jobkibar.recruitment.domain.NoticeEvent;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface NoticeEventRepository extends JpaRepository<NoticeEvent, UUID> {

    Page<NoticeEvent> findByNoticeId(UUID noticeId, Pageable pageable);

    /** Avis favoris de ce candidat dont un document a été ajouté ou retiré depuis qu'il les garde. */
    @Query("""
            select distinct e.noticeId from NoticeEvent e, FavoriteNotice f
            where f.userId = :userId and f.notice.id = e.noticeId and e.createdAt > f.createdAt
              and e.action in ('ADD_DOCUMENT', 'REMOVE_DOCUMENT')
            """)
    Set<UUID> findFavoritesWithNewDocuments(UUID userId);
}
