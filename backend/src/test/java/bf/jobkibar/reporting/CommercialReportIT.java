package bf.jobkibar.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin. Les dates sont lointaines : aucune autre classe n'y laisse de données. */
@Transactional
class CommercialReportIT extends IntegrationTest {

    private static final String REPORT = "/api/v1/admin/commercial";
    private static final String PAYMENTS = "/api/v1/admin/payments";
    private static final String SUBSCRIPTIONS = "/api/v1/admin/premium/subscriptions";

    private String bearer;
    private UUID plan;

    @BeforeEach
    void prepare() throws Exception {
        bearer = bearerFor(Roles.ADMIN_COMMERCIAL);
        plan = jdbc.queryForObject("""
                insert into premium_plan (name_fr, name_en, duration_days, price, active)
                values ('=Essai', 'Trial', 30, 500, false) returning id
                """, UUID.class);
    }

    @Test
    @DisplayName("Seuls les paiements confirmés et les campagnes vendues comptent, au jour près")
    void sumsRevenue() throws Exception {
        UUID buyer = candidate("Awa");
        pay(buyer, "CONFIRME", "2019-03-01T00:00:00Z", "ORANGE_MONEY");
        pay(buyer, "CONFIRME", "2019-03-31T23:59:59Z", "MOOV_MONEY");
        pay(buyer, "ECHOUE", "2019-03-10T10:00:00Z", "MOOV_MONEY");
        pay(buyer, "CONFIRME", "2019-02-28T23:59:59Z", "ORANGE_MONEY");
        pay(buyer, "CONFIRME", "2019-04-01T00:00:00Z", "ORANGE_MONEY");
        UUID campaign = campaign("ACTIVE", "2019-03-10", "2019-04-10", 250_000);
        campaign("BROUILLON", "2019-03-10", "2019-04-10", 90_000);
        jdbc.update("insert into campaign_daily_stat values (?, '2019-03-31', 100, 4), (?, '2019-04-01', 50, 1)",
                campaign, campaign);

        call(get(REPORT).param("from", "2019-03-01").param("to", "2019-03-31"), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.payments.total").value(2))
                .andExpect(jsonPath("$.payments.previous").value(1))
                .andExpect(jsonPath("$.revenue.premium").value(1000))
                .andExpect(jsonPath("$.revenue.campaigns").value(250_000))
                .andExpect(jsonPath("$.previousRevenue.premium").value(500))
                .andExpect(jsonPath("$.revenueSeries", hasSize(31)))
                .andExpect(jsonPath("$.revenueSeries[0].premium").value(500))
                .andExpect(jsonPath("$.revenueSeries[9].campaigns").value(250_000))
                .andExpect(jsonPath("$.revenueSeries[30].premium").value(500))
                .andExpect(jsonPath("$.runningCampaigns.total").value(1))
                .andExpect(jsonPath("$.runningCampaigns.previous").value(0))
                .andExpect(jsonPath("$.advertisers.total").value(1))
                .andExpect(jsonPath("$.audience.views").value(100))
                .andExpect(jsonPath("$.salesByPlan[0].plan").value("=Essai"))
                .andExpect(jsonPath("$.salesByPlan[0].amount").value(1000))
                .andExpect(jsonPath("$.paymentsByMethod", hasSize(2)))
                .andExpect(jsonPath("$.paymentsByStatus[?(@.status == 'ECHOUE')].count", contains(1)))
                .andExpect(content().string(not(containsString("Awa"))));
    }

    @Test
    @DisplayName("Au-delà d'un mois, l'évolution se lit par mois et ne perd aucun montant")
    void groupsByMonth() throws Exception {
        UUID buyer = candidate(null);
        pay(buyer, "CONFIRME", "2019-01-14T23:00:00Z", "ORANGE_MONEY");
        pay(buyer, "CONFIRME", "2019-01-15T00:00:00Z", "ORANGE_MONEY");
        pay(buyer, "CONFIRME", "2019-03-10T12:00:00Z", "ORANGE_MONEY");
        String report = call(get(REPORT).param("from", "2019-01-15").param("to", "2019-03-10"), bearer)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<String>>read(report, "$.revenueSeries[*].start"))
                .containsExactly("2019-01-15", "2019-02-01", "2019-03-01");
        assertThat(JsonPath.<List<Integer>>read(report, "$.revenueSeries[*].premium")).containsExactly(500, 0, 500);
        assertThat(JsonPath.<Integer>read(report, "$.revenue.premium")).isEqualTo(1000);
    }

    @Test
    void checksPeriod() throws Exception {
        call(get(REPORT), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value(LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1).toString()));
        refused("2019-03-02", "2019-03-01");
        refused("2019-01-01", "2020-01-02");
        refused("2019-01-01", LocalDate.now(ZoneOffset.UTC).plusDays(1).toString());
    }

    @Test
    @DisplayName("Les paiements se filtrent ; celui d'un compte supprimé reste, sans nom")
    void listsPayments() throws Exception {
        UUID buyer = candidate("Awa %");
        String reference = pay(buyer, "CONFIRME", "2019-03-01T10:00:00Z", "ORANGE_MONEY");
        String orphan = pay(candidate("Parti"), "CONFIRME", "2019-03-02T10:00:00Z", "MOOV_MONEY");
        jdbc.update("delete from app_user where full_name = 'Parti'");

        listed("$.content[*].reference", orphan, reference);
        call(get(PAYMENTS).param("from", "2019-03-01").param("to", "2019-03-31").param("q", "awa %"), bearer)
                .andExpect(jsonPath("$.content[*].reference", contains(reference)))
                .andExpect(jsonPath("$.content[0].plan").value("=Essai"))
                .andExpect(jsonPath("$.content[0].simulated").value(true));
        call(get(PAYMENTS).param("q", orphan), bearer)
                .andExpect(jsonPath("$.content[0].buyerName").value(nullValue()))
                .andExpect(jsonPath("$.content[0].buyerEmail").value(nullValue()));
        call(get(PAYMENTS).param("to", "2019-12-31").param("from", "2019-01-01").param("method", "MOOV_MONEY")
                .param("status", "CONFIRME"), bearer).andExpect(jsonPath("$.totalElements").value(1));

        call(get(PAYMENTS + "/export").param("q", reference), bearer).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(content().string(containsString(reference + ";2019-03-01 10:00;\"'=Essai\";ORANGE_MONEY;500;XOF")))
                .andExpect(content().string(not(containsString("Awa"))));
    }

    @Test
    @DisplayName("Un abonnement est actif, à venir, en attente, expiré ou non payé")
    void listsSubscriptions() throws Exception {
        String mark = "Abonné " + UUID.randomUUID();
        UUID buyer = candidate(mark);
        subscribe(buyer, "CONFIRME", -60, -30);
        subscribe(buyer, "CONFIRME", -5, 25);
        subscribe(buyer, "CONFIRME", 25, 55);
        subscribe(buyer, "EN_ATTENTE", null, null);
        subscribe(buyer, "ECHOUE", null, null);
        for (String state : List.of("EXPIRE", "ACTIF", "A_VENIR", "EN_ATTENTE", "NON_PAYE")) {
            call(get(SUBSCRIPTIONS).param("q", mark).param("state", state), bearer).andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].state", contains(state)));
        }
        for (String text : List.of(mark, mark.replace("é", "e").toUpperCase())) {
            call(get(SUBSCRIPTIONS).param("q", text), bearer).andExpect(jsonPath("$.totalElements").value(5));
        }
    }

    @Test
    @DisplayName("L'administrateur recrutement ne voit ni les ventes ni les acheteurs")
    void refusesRecruitment() throws Exception {
        String recruitment = bearerFor(Roles.ADMIN_RECRUITMENT);
        for (String url : List.of(REPORT, PAYMENTS, PAYMENTS + "/export", SUBSCRIPTIONS)) {
            call(get(url), recruitment).andExpect(status().isForbidden());
            call(get(url), candidateBearer()).andExpect(status().isForbidden());
        }
    }

    private void listed(String path, String... values) throws Exception {
        call(get(PAYMENTS).param("from", "2019-03-01").param("to", "2019-03-31"), bearer)
                .andExpect(jsonPath(path, contains(values)));
    }

    private void refused(String from, String to) throws Exception {
        call(get(REPORT).param("from", from).param("to", to), bearer).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("InvalidPeriod"));
    }

    private UUID candidate(String name) {
        return jdbc.queryForObject("""
                insert into app_user (email, password_hash, account_type, full_name)
                values (?, 'x', 'CANDIDATE', ?) returning id
                """, UUID.class, UUID.randomUUID() + "@test.jobkibar", name);
    }

    private String pay(UUID buyer, String status, String at, String method) {
        String reference = "JK-" + UUID.randomUUID().toString().substring(0, 20);
        UUID payment = jdbc.queryForObject("""
                insert into payment (reference, user_id, amount, currency, provider, method, status, created_at, confirmed_at)
                values (?, ?, 500, 'XOF', 'simulateur', ?, ?, ?::timestamptz, ?::timestamptz) returning id
                """, UUID.class, reference, buyer, method, status, at, status.equals("CONFIRME") ? at : null);
        jdbc.update("insert into premium_subscription (user_id, plan_id, payment_id, duration_days) values (?, ?, ?, 30)",
                buyer, plan, payment);
        return reference;
    }

    private void subscribe(UUID buyer, String status, Integer from, Integer to) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        String reference = pay(buyer, status, now.toString(), "ORANGE_MONEY");
        if (from != null) {
            jdbc.update("""
                    update premium_subscription set starts_at = ?, ends_at = ?
                    where payment_id = (select id from payment where reference = ?)
                    """, now.plusDays(from), now.plusDays(to), reference);
        }
    }

    private UUID campaign(String status, String start, String end, int price) {
        UUID advertiser = jdbc.queryForObject("insert into advertiser (name) values (?) returning id", UUID.class,
                "Annonceur " + UUID.randomUUID());
        return jdbc.queryForObject("""
                insert into campaign (advertiser_id, name, status, placement, start_date, end_date, title_fr, text_fr, price)
                values (?, 'Essai', ?, 'LISTE', ?::date, ?::date, 'Titre', 'Texte', ?) returning id
                """, UUID.class, advertiser, status, start, end, price);
    }
}
