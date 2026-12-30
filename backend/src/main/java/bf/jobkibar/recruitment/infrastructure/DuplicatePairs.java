package bf.jobkibar.recruitment.infrastructure;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Paires d'avis encore utiles qui décrivent peut-être la même offre, avec les mêmes critères que
 * {@link RecruitmentNoticeRepository#findPossibleDuplicates}. Une paire jugée différente n'est plus proposée.
 */
@Repository
public class DuplicatePairs {

    /**
     * Les avis encore utiles sont isolés d'abord : l'historique, qui ne cesse de grandir, n'est jamais comparé.
     * Deux offres d'une même page que la source distingue par leur référence ne sont pas des doublons.
     */
    private static final String PAIRS = """
            with live as materialized (
                select id, normalize_search(title) as title, url_key(source_url) as page, country_id, organization_id,
                    collected_reference, created_at
                from recruitment_notice
                where status not in ('EXPIRE', 'ARCHIVE', 'REJETE')),
            candidate as (
                select a.id as first_id, b.id as second_id
                from live a
                join live b on b.id > a.id
                    and coalesce(a.country_id = b.country_id, true)
                    and coalesce(a.organization_id = b.organization_id, true)
                where similarity(a.title, b.title) >= 0.5
                union
                select a.id, b.id
                from live a
                join live b on b.id > a.id and b.page = a.page
                where coalesce(a.collected_reference = b.collected_reference, true)),
            pair as (
                select first_id, second_id, coalesce(a.page = b.page, false) as same_page,
                    similarity(a.title, b.title) as likeness, greatest(a.created_at, b.created_at) as seen_at
                from candidate
                join live a on a.id = first_id
                join live b on b.id = second_id
                where not exists (select 1 from notice_distinct_pair d
                    where d.first_id = candidate.first_id and d.second_id = candidate.second_id))
            """;

    private final JdbcClient jdbc;

    DuplicatePairs(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @param likeness ressemblance des titres, de 0 à 1 */
    public record Pair(UUID firstId, UUID secondId, boolean samePage, double likeness) {
    }

    /** Les plus ressemblantes d'abord, puis les plus récentes. */
    public List<Pair> find(int size, long offset) {
        return jdbc.sql(PAIRS + """
                select first_id, second_id, same_page, likeness from pair
                order by same_page desc, likeness desc, seen_at desc, first_id, second_id
                limit :size offset :offset
                """).param("size", size).param("offset", offset).query(Pair.class).list();
    }

    public long count() {
        return jdbc.sql(PAIRS + "select count(*) from pair").query(Long.class).single();
    }

    /** Sans effet si la paire est déjà écartée. */
    public void markDistinct(UUID one, UUID other, UUID actorId) {
        jdbc.sql("""
                insert into notice_distinct_pair (first_id, second_id, decided_by)
                values (least(:one, :other), greatest(:one, :other), :actor) on conflict do nothing
                """).param("one", one).param("other", other).param("actor", actorId).update();
    }
}
