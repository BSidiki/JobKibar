package bf.jobkibar.advertising.infrastructure;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Affichages et clics, additionnés par jour. En SQL direct : l'addition se fait dans la base, sans rien perdre. */
@Repository
public class CampaignCounters {

    private final JdbcClient jdbc;

    CampaignCounters(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record Totals(long views, long clicks) {

        public static final Totals NONE = new Totals(0, 0);
    }

    public record Day(LocalDate day, long views, long clicks) {
    }

    /** Renvoie faux, sans rien compter, si la campagne n'est pas en cours. */
    public boolean add(UUID campaignId, LocalDate today, int views, int clicks) {
        return jdbc.sql("""
                insert into campaign_daily_stat (campaign_id, day, views, clicks)
                select id, :today, :views, :clicks from campaign
                where id = :id and status = 'ACTIVE' and :today between start_date and end_date
                on conflict (campaign_id, day) do update
                    set views = campaign_daily_stat.views + excluded.views,
                        clicks = campaign_daily_stat.clicks + excluded.clicks
                """)
                .param("id", campaignId).param("today", today).param("views", views).param("clicks", clicks)
                .update() > 0;
    }

    /** Une campagne jamais affichée est absente du résultat. */
    public Map<UUID, Totals> totals(Collection<UUID> campaignIds) {
        Map<UUID, Totals> totals = new HashMap<>();
        if (!campaignIds.isEmpty()) {
            jdbc.sql("select campaign_id, sum(views) as views, sum(clicks) as clicks from campaign_daily_stat"
                            + " where campaign_id in (:ids) group by campaign_id")
                    .param("ids", campaignIds)
                    .query((row, index) -> totals.put(row.getObject("campaign_id", UUID.class),
                            new Totals(row.getLong("views"), row.getLong("clicks"))))
                    .list();
        }
        return totals;
    }

    public record CampaignCount(long total, long running) {

        public static final CampaignCount NONE = new CampaignCount(0, 0);
    }

    /** Campagnes par annonceur. Un annonceur sans campagne est absent du résultat. */
    public Map<UUID, CampaignCount> campaigns(Collection<UUID> advertiserIds, LocalDate today) {
        Map<UUID, CampaignCount> counts = new HashMap<>();
        if (!advertiserIds.isEmpty()) {
            jdbc.sql("""
                    select advertiser_id, count(*) as total,
                        count(*) filter (where status = 'ACTIVE' and :today between start_date and end_date) as running
                    from campaign where advertiser_id in (:ids) group by advertiser_id
                    """)
                    .param("ids", advertiserIds).param("today", today)
                    .query((row, index) -> counts.put(row.getObject("advertiser_id", UUID.class),
                            new CampaignCount(row.getLong("total"), row.getLong("running"))))
                    .list();
        }
        return counts;
    }

    /** Jours où la campagne a été affichée, du plus récent au plus ancien : 366 au plus. */
    public List<Day> days(UUID campaignId) {
        return jdbc.sql("select day, views, clicks from campaign_daily_stat where campaign_id = :id order by day desc")
                .param("id", campaignId).query(Day.class).list();
    }
}
