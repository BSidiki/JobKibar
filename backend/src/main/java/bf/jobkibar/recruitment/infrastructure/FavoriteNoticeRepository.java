package bf.jobkibar.recruitment.infrastructure;

import bf.jobkibar.recruitment.domain.FavoriteNotice;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FavoriteNoticeRepository extends JpaRepository<FavoriteNotice, UUID> {

    @EntityGraph(attributePaths = {"notice", "notice.organization", "notice.country", "notice.category"})
    Page<FavoriteNotice> findByUserId(UUID userId, Pageable pageable);

    @Query("select f.notice.id from FavoriteNotice f where f.userId = :userId order by f.createdAt desc, f.id")
    List<UUID> findNoticeIds(UUID userId);

    long countByUserId(UUID userId);

    boolean existsByUserIdAndNoticeId(UUID userId, UUID noticeId);

    /** Sans effet si l'avis est déjà favori, même quand deux demandes arrivent ensemble. */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into favorite_notice (user_id, notice_id) values (:userId, :noticeId)
            on conflict (user_id, notice_id) do nothing
            """)
    void add(UUID userId, UUID noticeId);

    @Modifying
    @Query("delete from FavoriteNotice f where f.userId = :userId and f.notice.id = :noticeId")
    void remove(UUID userId, UUID noticeId);
}
