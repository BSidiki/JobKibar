package bf.jobkibar.reporting.infrastructure;

import bf.jobkibar.advertising.domain.Placement;
import bf.jobkibar.reporting.application.CommercialReportResponse.Audience;
import bf.jobkibar.reporting.application.CommercialReportResponse.MethodSales;
import bf.jobkibar.reporting.application.CommercialReportResponse.PlacementAudience;
import bf.jobkibar.reporting.application.CommercialReportResponse.PlanCount;
import bf.jobkibar.reporting.application.CommercialReportResponse.PlanSales;
import bf.jobkibar.reporting.application.CommercialReportResponse.Revenue;
import bf.jobkibar.reporting.application.CommercialReportResponse.RevenuePoint;
import bf.jobkibar.reporting.application.CommercialReportResponse.StateCount;
import bf.jobkibar.reporting.application.CommercialReportResponse.StatusCount;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Comptages commerciaux, en SQL direct et en lecture seule. Les jours sont en UTC, début et fin compris. */
@Repository
public class CommercialFigures {

    /** Une campagne en brouillon n'est pas vendue. */
    private static final String SOLD_CAMPAIGN = "status <> 'BROUILLON' and price is not null";

    private final JdbcClient jdbc;

    CommercialFigures(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public long confirmedPayments(LocalDate from, LocalDate to) {
        return period("select count(*) from payment where " + within("confirmed_at"), from, to)
                .query(Long.class).single();
    }

    public Revenue revenue(LocalDate from, LocalDate to) {
        return period("select (select coalesce(sum(amount), 0) from payment where " + within("confirmed_at") + ") as premium,"
                + " (select coalesce(sum(price), 0) from campaign where " + SOLD_CAMPAIGN
                + " and start_date between :from and :to) as campaigns", from, to).query(Revenue.class).single();
    }

    /** Un point par jour ou par mois, y compris ceux sans revenu. */
    public List<RevenuePoint> revenueSeries(LocalDate from, LocalDate to, boolean byMonth) {
        return period("""
                select greatest(step::date, :from) as start,
                    (select coalesce(sum(amount), 0) from payment
                        where confirmed_at >= greatest(step, cast(:from as date)::timestamp) at time zone 'UTC'
                          and confirmed_at < least(step + cast(:step as interval),
                              (cast(:to as date) + 1)::timestamp) at time zone 'UTC') as premium,
                    (select coalesce(sum(price), 0) from campaign
                        where %s and start_date between :from and :to
                          and start_date >= step and start_date < step + cast(:step as interval)) as campaigns
                from generate_series(date_trunc(:unit, cast(:from as timestamp)), cast(:to as timestamp),
                    cast(:step as interval)) as step
                order by step
                """.formatted(SOLD_CAMPAIGN), from, to)
                .param("unit", byMonth ? "month" : "day").param("step", byMonth ? "1 month" : "1 day")
                .query(RevenuePoint.class).list();
    }

    /** Un abonné n'est compté qu'une fois : ses périodes se suivent. */
    public List<PlanCount> subscribersByPlan(Instant moment) {
        return jdbc.sql("""
                select p.name_fr as plan, count(distinct s.user_id) as count
                from premium_subscription s join premium_plan p on p.id = s.plan_id
                where s.starts_at <= :moment and s.ends_at > :moment
                group by p.id, p.name_fr, p.duration_days order by p.duration_days, p.name_fr
                """).param("moment", Timestamp.from(moment)).query(PlanCount.class).list();
    }

    /** Le compte d'un acheteur supprimé emporte son abonnement : ses paiements restent, sans formule. */
    public List<PlanSales> salesByPlan(LocalDate from, LocalDate to) {
        return period("""
                select coalesce(l.name_fr, 'Compte supprimé') as plan, count(*) as count, sum(p.amount) as amount
                from payment p
                left join premium_subscription s on s.payment_id = p.id
                left join premium_plan l on l.id = s.plan_id
                where %s
                group by l.id, l.name_fr, l.duration_days order by l.duration_days nulls last, l.name_fr
                """.formatted(within("p.confirmed_at")), from, to).query(PlanSales.class).list();
    }

    public List<MethodSales> paymentsByMethod(LocalDate from, LocalDate to) {
        return period("select method, count(*) as count, sum(amount) as amount from payment where "
                + within("confirmed_at") + " group by method order by amount desc", from, to)
                .query(MethodSales.class).list();
    }

    public List<StatusCount> paymentsByStatus(LocalDate from, LocalDate to) {
        return period("select status, count(*) as count from payment where " + within("created_at")
                + " group by status order by count desc", from, to).query(StatusCount.class).list();
    }

    /** Même règle que {@code Campaign.stateOn}. Un état sans campagne est absent. */
    public List<StateCount> campaignsByState(LocalDate today) {
        return jdbc.sql("""
                select case when status = 'BROUILLON' then 'BROUILLON'
                        when end_date < :today then 'TERMINEE'
                        when status = 'SUSPENDUE' then 'SUSPENDUE'
                        when start_date > :today then 'PROGRAMMEE'
                        else 'EN_COURS' end as state,
                    count(*) as count
                from campaign group by 1 order by 2 desc
                """).param("today", today).query(StateCount.class).list();
    }

    /** D'après le statut actuel : les suspensions passées ne sont pas datées. */
    public long runningCampaigns(LocalDate day) {
        return running("count(*)", day);
    }

    /** Annonceurs dont une campagne court ce jour-là. */
    public long runningAdvertisers(LocalDate day) {
        return running("count(distinct advertiser_id)", day);
    }

    public Audience audience(LocalDate from, LocalDate to) {
        return period("select coalesce(sum(views), 0) as views, coalesce(sum(clicks), 0) as clicks"
                + " from campaign_daily_stat where day between :from and :to", from, to).query(Audience.class).single();
    }

    /** Un emplacement sans campagne est absent. */
    public List<PlacementAudience> placements(LocalDate from, LocalDate to, LocalDate today) {
        return period("""
                select c.placement,
                    count(*) filter (where c.status = 'ACTIVE' and :today between c.start_date and c.end_date) as running,
                    coalesce(sum(s.views), 0) as views, coalesce(sum(s.clicks), 0) as clicks
                from campaign c
                left join (select campaign_id, sum(views) as views, sum(clicks) as clicks from campaign_daily_stat
                    where day between :from and :to group by campaign_id) s on s.campaign_id = c.id
                group by c.placement
                """, from, to).param("today", today).query((row, index) -> new PlacementAudience(
                        Placement.valueOf(row.getString("placement")), row.getLong("running"), row.getLong("views"),
                        row.getLong("clicks"))).list();
    }

    private long running(String count, LocalDate day) {
        return jdbc.sql("select " + count
                        + " from campaign where status = 'ACTIVE' and :day between start_date and end_date")
                .param("day", day).query(Long.class).single();
    }

    private JdbcClient.StatementSpec period(String sql, LocalDate from, LocalDate to) {
        return jdbc.sql(sql).param("from", from).param("to", to);
    }

    /** Nom de colonne fixé dans cette classe, jamais reçu de l'extérieur. */
    private static String within(String column) {
        return column + " >= cast(:from as date)::timestamp at time zone 'UTC' and "
                + column + " < (cast(:to as date) + 1)::timestamp at time zone 'UTC'";
    }
}
