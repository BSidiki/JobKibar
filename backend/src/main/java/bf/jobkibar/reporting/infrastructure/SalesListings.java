package bf.jobkibar.reporting.infrastructure;

import bf.jobkibar.payment.domain.Deposit;
import bf.jobkibar.payment.domain.DepositStatus;
import bf.jobkibar.reporting.application.DepositRow;
import bf.jobkibar.reporting.application.PaymentFilter;
import bf.jobkibar.reporting.application.PaymentRow;
import bf.jobkibar.reporting.application.SubscriptionRow;
import bf.jobkibar.reporting.application.SubscriptionState;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

/** Paiements et abonnements avec leur acheteur, en SQL direct et en lecture seule. */
@Repository
public class SalesListings {

    private static final String PAYMENTS = """
            from payment p
            left join app_user u on u.id = p.user_id
            left join premium_subscription s on s.payment_id = p.id
            left join premium_plan l on l.id = s.plan_id
            """;

    private static final String SUBSCRIPTIONS = """
            from (select s.id, l.name_fr as plan, u.full_name as subscriber_name, u.email as subscriber_email,
                    u.phone as subscriber_phone, p.reference as payment_reference, s.created_at, s.starts_at, s.ends_at,
                    case when s.starts_at is null and p.status = 'EN_ATTENTE' then 'EN_ATTENTE'
                        when s.starts_at is null then 'NON_PAYE'
                        when s.ends_at <= :now then 'EXPIRE'
                        when s.starts_at > :now then 'A_VENIR'
                        else 'ACTIF' end as state
                from premium_subscription s
                join premium_plan l on l.id = s.plan_id
                join app_user u on u.id = s.user_id
                join payment p on p.id = s.payment_id) as subscription
            """;

    private static final String DEPOSITS = """
            from deposit d
            join payment p on p.id = d.payment_id
            left join deposit_sender x on x.deposit_id = d.id
            left join app_user u on u.id = p.user_id
            left join app_user a on a.id = d.decided_by
            left join premium_subscription s on s.payment_id = p.id
            left join premium_plan l on l.id = s.plan_id
            """;

    private final JdbcClient jdbc;

    SalesListings(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Du plus récent au plus ancien. */
    public Page<PaymentRow> payments(PaymentFilter filter, String simulator, Pageable pageable) {
        List<String> conditions = new ArrayList<>(List.of("true"));
        Map<String, Object> params = new HashMap<>();
        if (StringUtils.hasText(filter.q())) {
            conditions.add(contains("p.reference", "u.full_name", "u.email"));
            params.put("q", filter.q().strip());
        }
        if (filter.status() != null) {
            conditions.add("p.status = :status");
            params.put("status", filter.status().name());
        }
        if (filter.method() != null) {
            conditions.add("p.method = :method");
            params.put("method", filter.method().name());
        }
        if (filter.from() != null) {
            conditions.add("p.created_at >= cast(:from as date)::timestamp at time zone 'UTC'");
            params.put("from", filter.from());
        }
        if (filter.to() != null) {
            conditions.add("p.created_at < (cast(:to as date) + 1)::timestamp at time zone 'UTC'");
            params.put("to", filter.to());
        }
        String found = PAYMENTS + "where " + String.join(" and ", conditions);
        long total = jdbc.sql("select count(*) " + found).params(params).query(Long.class).single();
        List<PaymentRow> rows = jdbc.sql("select p.reference, p.status, p.method, p.amount, p.currency,"
                        + " p.provider = :simulator as simulated, l.name_fr as plan, u.full_name as buyer_name,"
                        + " u.email as buyer_email, p.created_at, p.confirmed_at " + found
                        + " order by p.created_at desc, p.id limit :size offset :offset")
                .params(params).param("simulator", simulator)
                .param("size", pageable.getPageSize()).param("offset", pageable.getOffset())
                .query(PaymentRow.class).list();
        return new PageImpl<>(rows, pageable, total);
    }

    /** Du plus récent au plus ancien. */
    public Page<SubscriptionRow> subscriptions(String q, SubscriptionState state, Instant now, Pageable pageable) {
        List<String> conditions = new ArrayList<>(List.of("true"));
        Map<String, Object> params = new HashMap<>(Map.of("now", Timestamp.from(now)));
        if (StringUtils.hasText(q)) {
            conditions.add(contains("subscriber_name", "subscriber_email", "subscriber_phone"));
            params.put("q", q.strip());
        }
        if (state != null) {
            conditions.add("state = :state");
            params.put("state", state.name());
        }
        String found = SUBSCRIPTIONS + "where " + String.join(" and ", conditions);
        long total = jdbc.sql("select count(*) " + found).params(params).query(Long.class).single();
        List<SubscriptionRow> rows = jdbc.sql(
                        "select * " + found + " order by created_at desc, id limit :size offset :offset")
                .params(params).param("size", pageable.getPageSize()).param("offset", pageable.getOffset())
                .query(SubscriptionRow.class).list();
        return new PageImpl<>(rows, pageable, total);
    }

    /** Dépôts déclarés : ceux à vérifier du plus ancien au plus récent, les autres dans l'ordre inverse. */
    public Page<DepositRow> deposits(String q, DepositStatus status, Pageable pageable) {
        List<String> conditions = new ArrayList<>(List.of("d.status <> 'ATTENDU'"));
        Map<String, Object> params = new HashMap<>();
        if (StringUtils.hasText(q)) {
            conditions.add("(" + contains("p.reference", "d.transaction_id", "x.phone", "u.full_name", "u.email")
                    + " or (:key <> '' and d.transaction_key = :key))");
            params.put("q", q.strip());
            params.put("key", Deposit.keyOf(q));
        }
        if (status != null) {
            conditions.add("d.status = :status");
            params.put("status", status.name());
        }
        String found = DEPOSITS + "where " + String.join(" and ", conditions);
        long total = jdbc.sql("select count(*) " + found).params(params).query(Long.class).single();
        List<DepositRow> rows = jdbc.sql("select d.id, p.reference, d.status, d.method, p.amount, l.name_fr as plan,"
                        + " d.account_number, d.transaction_id, d.declarations, d.declared_at, x.phone as sender_phone,"
                        + " x.proof is not null as has_proof, u.full_name as buyer_name, u.email as buyer_email,"
                        + " a.full_name as decided_by, d.decided_at, d.refusal_reason " + found
                        + " order by (d.status = 'A_VERIFIER') desc,"
                        + " case when d.status = 'A_VERIFIER' then d.declared_at end, d.decided_at desc, d.id"
                        + " limit :size offset :offset")
                .params(params).param("size", pageable.getPageSize()).param("offset", pageable.getOffset())
                .query(DepositRow.class).list();
        return new PageImpl<>(rows, pageable, total);
    }

    /** Recherche littérale : {@code %} et {@code _} n'ont pas de sens particulier. La casse et les accents non plus. */
    private static String contains(String... columns) {
        List<String> tests = new ArrayList<>();
        for (String column : columns) {
            tests.add("position(normalize_search(:q) in normalize_search(" + column + ")) > 0");
        }
        return "(" + String.join(" or ", tests) + ")";
    }
}
