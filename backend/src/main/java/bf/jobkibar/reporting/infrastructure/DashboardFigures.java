package bf.jobkibar.reporting.infrastructure;

import bf.jobkibar.reporting.application.DashboardResponse.CountryCount;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Comptages en SQL direct : ils traversent les modules, en lecture seule. */
@Repository
public class DashboardFigures {

    private final JdbcClient jdbc;

    DashboardFigures(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public long publishedNotices() {
        return jdbc.sql("select count(*) from recruitment_notice where status = 'PUBLIE'").query(Long.class).single();
    }

    /** Avis en ligne à un moment passé, d'après l'historique : le dernier événement d'alors donne le statut d'alors. */
    public long publishedNoticesAt(Instant moment) {
        return countAt("""
                select count(*) from (
                    select distinct on (notice_id) to_status from recruitment_notice_event
                    where created_at < :moment
                    order by notice_id, created_at desc) as latest
                where to_status = 'PUBLIE'
                """, moment);
    }

    /** Comptes encore existants, créés avant ce moment : un compte supprimé ne laisse pas de trace. */
    public long candidatesAt(Instant moment) {
        return countAt("select count(*) from app_user where account_type = 'CANDIDATE' and created_at < :moment", moment);
    }

    /** Organismes actifs aujourd'hui, créés avant ce moment. */
    public long organizationsAt(Instant moment) {
        return countAt("select count(*) from organization where active and created_at < :moment", moment);
    }

    public long premiumSubscribersAt(Instant moment) {
        return countAt("""
                select count(distinct user_id) from premium_subscription
                where starts_at <= :moment and ends_at > :moment
                """, moment);
    }

    public List<CountryCount> publishedByCountry() {
        return jdbc.sql("""
                select c.code as country_code, c.name_fr as country_name, count(n.id) as count
                from country c left join recruitment_notice n on n.country_id = c.id and n.status = 'PUBLIE'
                where c.active or n.id is not null
                group by c.code, c.name_fr order by c.name_fr
                """).query(CountryCount.class).list();
    }

    private long countAt(String sql, Instant moment) {
        return jdbc.sql(sql).param("moment", Timestamp.from(moment)).query(Long.class).single();
    }
}
