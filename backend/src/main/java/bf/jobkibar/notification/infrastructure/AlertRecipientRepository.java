package bf.jobkibar.notification.infrastructure;

import bf.jobkibar.notification.domain.AlertRecipient;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface AlertRecipientRepository extends JpaRepository<AlertRecipient, UUID> {

    @Modifying
    @Query(nativeQuery = true, value = """
            insert into alert_recipient (user_id, language) values (:userId, :language)
            on conflict (user_id) do update set language = excluded.language
            """)
    void register(UUID userId, String language);

    /** Candidats ayant une alerte active et non traités depuis cette date, en commençant par ceux qui attendent le plus. */
    @Query("select r from AlertRecipient r where (r.lastCheckedAt is null or r.lastCheckedAt <= :before) "
            + "and exists (select 1 from SavedSearch s where s.userId = r.userId and s.alertSince is not null) "
            + "order by r.lastCheckedAt asc nulls first, r.userId")
    List<AlertRecipient> findDue(Instant before);

    /** E-mails d'alerte partis depuis cette date. Les avis d'un même e-mail portent la même heure d'envoi. */
    @Query(nativeQuery = true,
            value = "select count(distinct (user_id, sent_at)) from alerted_notice where sent_at > :since")
    long countSentAfter(Instant since);

    @Transactional
    @Modifying
    @Query("update AlertRecipient r set r.lastCheckedAt = :at where r.userId = :userId")
    void markChecked(UUID userId, Instant at);

    @Modifying
    @Query("update AlertRecipient r set r.lastCheckedAt = :at, r.lastSentAt = :at where r.userId = :userId")
    void markSent(UUID userId, Instant at);

    @Modifying
    @Query(nativeQuery = true, value = """
            insert into alert_recipient (user_id, language, news_seen_at) values (:userId, 'fr', :at)
            on conflict (user_id) do update set news_seen_at = excluded.news_seen_at
            """)
    void markNewsSeen(UUID userId, Instant at);

    @Modifying
    @Query(nativeQuery = true, value = """
            insert into alert_recipient (user_id, language, deadline_reminders, notice_updates, muted_types,
                                         alert_frequency)
            values (:userId, 'fr', :deadlineReminders, :noticeUpdates, cast(:mutedTypes as varchar[]), :frequency)
            on conflict (user_id) do update
            set deadline_reminders = excluded.deadline_reminders, notice_updates = excluded.notice_updates,
                muted_types = excluded.muted_types, alert_frequency = excluded.alert_frequency
            """)
    void saveSettings(UUID userId, boolean deadlineReminders, boolean noticeUpdates, String[] mutedTypes,
            String frequency);

    @Query(nativeQuery = true, value = "select notice_id from alerted_notice where user_id = :userId")
    Set<UUID> findAlertedNotices(UUID userId);

    /** Sans effet si le compte ou l'avis vient d'être effacé. */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into alerted_notice (user_id, notice_id, sent_at)
            select u.id, n.id, :at from app_user u, recruitment_notice n where u.id = :userId and n.id in (:noticeIds)
            on conflict (user_id, notice_id) do nothing
            """)
    void recordAlerted(UUID userId, Set<UUID> noticeIds, Instant at);

    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = "delete from alerted_notice where sent_at < :before")
    void forgetAlertedBefore(Instant before);
}
