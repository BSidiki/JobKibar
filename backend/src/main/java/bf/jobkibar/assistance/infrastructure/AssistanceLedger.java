package bf.jobkibar.assistance.infrastructure;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Accords et compteurs, jamais de texte. En SQL direct : chaque compteur change en une seule instruction, sans rien perdre. */
@Repository
public class AssistanceLedger {

    private final JdbcClient jdbc;

    AssistanceLedger(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @param since version la plus ancienne du texte d'accord encore valable */
    public boolean hasConsent(UUID userId, String provider, String since) {
        return jdbc.sql("select exists (select 1 from assistance_consent where user_id = :user and provider = :provider"
                        + " and withdrawn_at is null and text_version collate \"C\" >= :since)")
                .param("user", userId).param("provider", provider).param("since", since).query(Boolean.class).single();
    }

    public void giveConsent(UUID userId, String provider, String textVersion, Instant now) {
        jdbc.sql("""
                insert into assistance_consent (user_id, provider, text_version, given_at)
                values (:user, :provider, :version, :now)
                on conflict (user_id) do update set provider = excluded.provider, text_version = excluded.text_version,
                    given_at = excluded.given_at, withdrawn_at = null
                """)
                .param("user", userId).param("provider", provider).param("version", textVersion)
                .param("now", now.atOffset(ZoneOffset.UTC)).update();
    }

    public void withdrawConsent(UUID userId, Instant now) {
        jdbc.sql("update assistance_consent set withdrawn_at = :now where user_id = :user and withdrawn_at is null")
                .param("user", userId).param("now", now.atOffset(ZoneOffset.UTC)).update();
    }

    public int used(UUID userId, String feature, LocalDate month) {
        return jdbc.sql("select used from assistance_usage where user_id = :user and feature = :feature and month = :month")
                .param("user", userId).param("feature", feature).param("month", month)
                .query(Integer.class).optional().orElse(0);
    }

    /** Compte une utilisation. Faux, sans rien compter, si la limite est atteinte. */
    public boolean reserve(UUID userId, String feature, LocalDate month, int limit) {
        return jdbc.sql("""
                insert into assistance_usage (user_id, feature, month, used) values (:user, :feature, :month, 1)
                on conflict (user_id, feature, month) do update set used = assistance_usage.used + 1
                    where assistance_usage.used < :limit
                """)
                .param("user", userId).param("feature", feature).param("month", month).param("limit", limit)
                .update() > 0;
    }

    /** Rend une utilisation qui n'a rien donné. */
    public void giveBack(UUID userId, String feature, LocalDate month) {
        jdbc.sql("update assistance_usage set used = used - 1"
                        + " where user_id = :user and feature = :feature and month = :month and used > 0")
                .param("user", userId).param("feature", feature).param("month", month).update();
    }

    public long spentMicros(LocalDate month) {
        return jdbc.sql("select cost_micros from assistance_spending where month = :month")
                .param("month", month).query(Long.class).optional().orElse(0L);
    }

    public void spend(LocalDate month, long costMicros) {
        jdbc.sql("""
                insert into assistance_spending (month, calls, cost_micros) values (:month, 1, :cost)
                on conflict (month) do update set calls = assistance_spending.calls + 1,
                    cost_micros = assistance_spending.cost_micros + excluded.cost_micros
                """)
                .param("month", month).param("cost", costMicros).update();
    }
}
