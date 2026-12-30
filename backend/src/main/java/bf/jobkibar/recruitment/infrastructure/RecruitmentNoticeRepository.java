package bf.jobkibar.recruitment.infrastructure;

import bf.jobkibar.recruitment.domain.NoticeStatus;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RecruitmentNoticeRepository
        extends JpaRepository<RecruitmentNotice, UUID>, JpaSpecificationExecutor<RecruitmentNotice> {

    @Override
    @EntityGraph(attributePaths = {"organization", "country", "category", "source"})
    Page<RecruitmentNotice> findAll(Specification<RecruitmentNotice> spec, Pageable pageable);

    List<RecruitmentNotice> findByStatusAndDeadlineBefore(NoticeStatus status, LocalDate date);

    /**
     * Nouvelle version d'un avis dont seuls les documents changent : une validation préparée avant est ainsi refusée.
     * Renvoie 0 si l'avis n'est plus à cette version.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RecruitmentNotice n set n.version = n.version + 1, n.updatedAt = :now "
            + "where n.id = :id and n.version = :version")
    int advanceVersion(UUID id, long version, Instant now);

    @Query("select count(n) from RecruitmentNotice n where n.collected.collectedAt > :since")
    long countCollectedSince(Instant since);

    /**
     * Avis déjà connu pour cette offre, quel que soit son statut : un avis rejeté n'est pas proposé de nouveau.
     *
     * @param reference vide si la page ne présente qu'une offre
     */
    @Query(nativeQuery = true, value = """
            select * from recruitment_notice
            where (url_key(collected_url) = url_key(:url) and coalesce(collected_reference, '') = :reference)
               or (:reference = '' and url_key(source_url) = url_key(:url))
            order by created_at
            limit 1
            """)
    Optional<RecruitmentNotice> findKnownOffer(String url, String reference);

    /**
     * Avis qui décrivent peut-être la même offre : même page d'origine, ou titre proche sans que le pays ni
     * l'organisme ne se contredisent. Les plus ressemblants d'abord.
     */
    @Query(nativeQuery = true, value = """
            select other.* from recruitment_notice notice
            join recruitment_notice other on other.id <> notice.id
            cross join lateral (select
                coalesce(url_key(other.source_url) = url_key(notice.source_url), false) as same_page,
                similarity(normalize_search(other.title), normalize_search(notice.title)) as likeness) as compared
            where notice.id = :id
              and (same_page or (likeness >= 0.5
                  and coalesce(other.country_id = notice.country_id, true)
                  and coalesce(other.organization_id = notice.organization_id, true)))
              and not exists (select 1 from notice_distinct_pair decided
                  where decided.first_id = least(notice.id, other.id)
                    and decided.second_id = greatest(notice.id, other.id))
            order by same_page desc, likeness desc, other.created_at desc
            limit 5
            """)
    List<RecruitmentNotice> findPossibleDuplicates(UUID id);

    record StatusCount(NoticeStatus status, long notices) {
    }

    @Query("""
            select new bf.jobkibar.recruitment.infrastructure.RecruitmentNoticeRepository$StatusCount(n.status, count(n))
            from RecruitmentNotice n group by n.status
            """)
    List<StatusCount> countByStatus();

    record OrganizationCount(UUID organizationId, long notices) {
    }

    @Query("""
            select new bf.jobkibar.recruitment.infrastructure.RecruitmentNoticeRepository$OrganizationCount(
                n.organization.id, count(n))
            from RecruitmentNotice n
            where n.organization.id in :organizationIds
              and n.status = bf.jobkibar.recruitment.domain.NoticeStatus.PUBLIE
              and (n.deadline is null or n.deadline >= :today)
            group by n.organization.id
            """)
    List<OrganizationCount> countPublishedByOrganization(Collection<UUID> organizationIds, LocalDate today);

    record NoticeState(UUID id, NoticeStatus status, LocalDate deadline, String categoryCode) {
    }

    /** Un avis EXPIRE vient toujours de PUBLIE et ne se modifie pas : son contenu a déjà été public. */
    @Query("""
            select new bf.jobkibar.recruitment.infrastructure.RecruitmentNoticeRepository$NoticeState(
                n.id, n.status, n.deadline, c.code)
            from RecruitmentNotice n left join n.category c
            where n.id in :ids
              and n.status in (bf.jobkibar.recruitment.domain.NoticeStatus.PUBLIE,
                bf.jobkibar.recruitment.domain.NoticeStatus.EXPIRE)
            """)
    List<NoticeState> findOncePublic(Collection<UUID> ids);
}
