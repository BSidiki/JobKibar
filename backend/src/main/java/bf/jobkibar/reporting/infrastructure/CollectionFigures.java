package bf.jobkibar.reporting.infrastructure;

import bf.jobkibar.reporting.application.CollectionOverviewResponse.CollectedNotices;
import bf.jobkibar.reporting.application.CollectionOverviewResponse.SourceStates;
import bf.jobkibar.reporting.application.ReferenceUsageResponse.CategoryUsage;
import bf.jobkibar.reporting.application.ReferenceUsageResponse.SectorUsage;
import bf.jobkibar.reporting.application.ReferenceUsageResponse.SourceUsage;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Comptages de la collecte et des référentiels, en SQL direct et en lecture seule. */
@Repository
public class CollectionFigures {

    /** Référentiels comptés. Leur nom de table n'est jamais reçu de l'extérieur. */
    public enum ReferenceTable {
        SOURCE, ORGANIZATION, CATEGORY
    }

    private final JdbcClient jdbc;

    CollectionFigures(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Éléments actifs aujourd'hui, créés avant ce moment. */
    public long activeCreatedBefore(ReferenceTable table, Instant moment) {
        return jdbc.sql("select count(*) from " + table.name().toLowerCase(Locale.ROOT)
                        + " where active and created_at <= :moment")
                .param("moment", Timestamp.from(moment)).query(Long.class).single();
    }

    /** La liste des informations obligatoires est celle de {@code RecruitmentNotice.missingFields}. */
    public CollectedNotices collectedNotices(Instant startOfDay) {
        return jdbc.sql("""
                select count(*) as detected,
                    count(*) filter (where collected_at >= :start) as today,
                    count(*) filter (where status = 'BROUILLON' and not complete) as to_complete,
                    count(*) filter (where status = 'BROUILLON' and complete) as to_review,
                    count(*) filter (where status = 'A_VERIFIER') as in_review,
                    count(*) filter (where status = 'VALIDE') as ready,
                    count(*) filter (where status in ('REJETE', 'ARCHIVE')) as set_aside
                from (select status, collected_at,
                        description is not null and language is not null and organization_id is not null
                        and country_id is not null and category_id is not null and source_id is not null
                        and source_url is not null and publication_date is not null as complete
                    from recruitment_notice where collected_at is not null) as collected
                """).param("start", Timestamp.from(startOfDay)).query(CollectedNotices.class).single();
    }

    public SourceStates sourceStates() {
        return jdbc.sql("""
                select count(*) filter (where active and collection_authorized) as authorized,
                    count(*) filter (where active and not collection_authorized) as unauthorized,
                    count(*) filter (where not active) as inactive
                from source
                """).query(SourceStates.class).single();
    }

    /** Début inclus, fin exclue. */
    public long collectedBetween(Instant from, Instant to) {
        return jdbc.sql("select count(*) from recruitment_notice where collected_at >= :from and collected_at < :to")
                .param("from", Timestamp.from(from)).param("to", Timestamp.from(to)).query(Long.class).single();
    }

    /** Null si la collecte n'a jamais rien déposé. */
    public Instant lastCollectedAt() {
        Timestamp last = jdbc.sql("select max(collected_at) from recruitment_notice")
                .query((row, index) -> row.getTimestamp(1)).list().getFirst();
        return last == null ? null : last.toInstant();
    }

    public List<SourceUsage> sourceUsage() {
        return jdbc.sql("""
                select s.id as source_id, count(n.id) as notices, count(n.collected_at) as collected,
                    max(n.collected_at) as last_collected_at
                from source s left join recruitment_notice n on n.source_id = s.id
                group by s.id
                """).query(SourceUsage.class).list();
    }

    public List<CategoryUsage> categoryUsage() {
        return jdbc.sql("""
                select c.id as category_id, count(n.id) as notices,
                    count(n.id) filter (where n.status = 'PUBLIE') as published
                from category c left join recruitment_notice n on n.category_id = c.id
                group by c.id
                """).query(CategoryUsage.class).list();
    }

    /** Un secteur sans organisme est absent. */
    public List<SectorUsage> sectorUsage() {
        return jdbc.sql("""
                select o.sector, count(distinct o.id) filter (where o.active) as organizations,
                    count(n.id) filter (where n.status = 'PUBLIE') as published
                from organization o left join recruitment_notice n on n.organization_id = o.id
                where o.sector is not null
                group by o.sector
                """).query(SectorUsage.class).list();
    }
}
