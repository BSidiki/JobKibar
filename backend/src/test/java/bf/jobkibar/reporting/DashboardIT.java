package bf.jobkibar.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin. Les autres classes laissent des données : seuls les écarts sont vérifiés. */
@Transactional
class DashboardIT extends IntegrationTest {

    private static final String DASHBOARD = "/api/v1/admin/dashboard";

    @Test
    @DisplayName("Les avis en ligne à une date passée viennent de l'historique, pas du statut actuel")
    void readsPastFromHistory() throws Exception {
        String bearer = bearerFor(Roles.SUPER_ADMIN);
        String before = dashboard(bearer);

        Instant now = Instant.now();
        String online = insertNotice("En ligne depuis deux mois", "PUBLIE", "null");
        event(online, "PUBLIE", now.minus(65, ChronoUnit.DAYS));
        String expired = insertNotice("Expiré depuis", "EXPIRE", "null");
        event(expired, "PUBLIE", now.minus(65, ChronoUnit.DAYS));
        event(expired, "EXPIRE", now.minus(1, ChronoUnit.HOURS));
        String recent = insertNotice("Mis en ligne hier", "PUBLIE", "null");
        event(recent, "BROUILLON", now.minus(40, ChronoUnit.DAYS));
        event(recent, "PUBLIE", now.minus(1, ChronoUnit.DAYS));
        insertNotice("Jamais publié", "BROUILLON", "null");

        String after = dashboard(bearer);
        assertThat(growth(before, after, "$.publishedNotices.total")).isEqualTo(2);
        assertThat(growth(before, after, "$.publishedNotices.thirtyDaysAgo")).isEqualTo(2);
        assertThat(growth(before, after, "$.publishedByMonth[0].count")).isZero();
        assertThat(growth(before, after, "$.publishedByMonth[5].count")).isEqualTo(2);
        assertThat(growth(before, after, "$.publishedByCountry[0].count")).isEqualTo(2);
        assertThat(growth(before, after, "$.organizations.total")).isEqualTo(4);
        assertThat(JsonPath.<String>read(after, "$.publishedByMonth[5].month"))
                .isEqualTo(YearMonth.now(ZoneOffset.UTC).toString());
        assertThat(JsonPath.<String>read(after, "$.publishedByCountry[0].countryCode")).isEqualTo("BF");
    }

    @Test
    @DisplayName("Un administrateur n'est pas compté comme candidat, une période Premium finie non plus comme abonnement")
    void countsCandidatesAndSubscribers() throws Exception {
        String bearer = bearerFor(Roles.ADMIN_COMMERCIAL);
        String before = dashboard(bearer);

        createUser(Roles.ADMIN_RECRUITMENT);
        UUID subscriber = candidate();
        subscribe(subscriber, -10, 20);
        subscribe(subscriber, 20, 50);
        subscribe(candidate(), -40, -10);

        String after = dashboard(bearer);
        assertThat(growth(before, after, "$.candidates.total")).isEqualTo(2);
        assertThat(growth(before, after, "$.premiumSubscribers.total")).isEqualTo(1);
        assertThat(growth(before, after, "$.premiumSubscribers.thirtyDaysAgo")).isEqualTo(1);
    }

    @Test
    @DisplayName("Un candidat n'a pas accès au tableau de bord")
    void refusesCandidates() throws Exception {
        call(get(DASHBOARD), candidateBearer()).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Les avis se comptent par statut, sans oublier les statuts vides, et sans l'administrateur commercial")
    void countsNoticesByStatus() throws Exception {
        String url = "/api/v1/admin/notices/counts";
        String bearer = bearerFor(Roles.ADMIN_RECRUITMENT);
        String before = call(get(url), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8)).andReturn().getResponse().getContentAsString();
        insertNotice("Un", "A_VERIFIER", "null");
        insertNotice("Deux", "A_VERIFIER", "null");

        String after = call(get(url), bearer).andReturn().getResponse().getContentAsString();
        assertThat(growth(before, after, "$.A_VERIFIER")).isEqualTo(2);
        assertThat(growth(before, after, "$.PUBLIE")).isZero();
        call(get(url), bearerFor(Roles.ADMIN_COMMERCIAL)).andExpect(status().isForbidden());
    }

    private String dashboard(String bearer) throws Exception {
        return call(get(DASHBOARD), bearer).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static int growth(String before, String after, String path) {
        return JsonPath.<Integer>read(after, path) - JsonPath.<Integer>read(before, path);
    }

    private void event(String notice, String status, Instant at) {
        jdbc.update("""
                insert into recruitment_notice_event (notice_id, action, to_status, actor_id, created_at)
                values (?::uuid, 'UPDATE', ?, (select id from app_user where account_type = 'ADMIN' limit 1), ?)
                """, notice, status, at.atOffset(ZoneOffset.UTC));
    }

    private UUID candidate() {
        return jdbc.queryForObject("""
                insert into app_user (email, password_hash, account_type) values (?, 'x', 'CANDIDATE') returning id
                """, UUID.class, UUID.randomUUID() + "@test.jobkibar");
    }

    /** Période en jours, relative à maintenant. */
    private void subscribe(UUID user, int from, int to) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        UUID payment = jdbc.queryForObject("""
                insert into payment (reference, user_id, amount, currency, provider, status, confirmed_at)
                values (?, ?, 500, 'XOF', 'ESSAI', 'CONFIRME', now()) returning id
                """, UUID.class, UUID.randomUUID().toString().substring(0, 30), user);
        jdbc.update("""
                insert into premium_subscription (user_id, plan_id, payment_id, duration_days, starts_at, ends_at)
                values (?, (select id from premium_plan limit 1), ?, 30, ?, ?)
                """, user, payment, now.plusDays(from), now.plusDays(to));
    }
}
