package bf.jobkibar.subscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.payment.application.PaymentService;
import bf.jobkibar.payment.application.Transaction;
import bf.jobkibar.payment.application.Transaction.State;
import bf.jobkibar.payment.simulator.SimulatedProvider;
import bf.jobkibar.support.IntegrationTest;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** Achat de bout en bout, avec le simulateur de paiement et une vraie base. */
class PremiumIT extends IntegrationTest {

    private static final String PREMIUM = "/api/v1/candidate/premium";
    private static final String PLANS = "/api/v1/admin/premium/plans";
    private static final String NOTIFICATIONS = "/api/v1/public/payments/notifications/simulateur";

    @Autowired
    private PaymentService payments;
    @Autowired
    private SimulatedProvider provider;

    private String bearer;
    private String plan;

    @BeforeEach
    void prepare() throws Exception {
        // Formules de départ créées avec la base.
        cleanUp();
        bearer = candidateBearer();
        plan = read(call(json(post(PLANS), plan("Mensuel", 30, "1000", true)), bearerFor(Roles.ADMIN_COMMERCIAL))
                .andExpect(status().isCreated()), "$.id");
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from premium_subscription");
        jdbc.update("delete from payment");
        jdbc.update("delete from premium_plan");
    }

    @Test
    @DisplayName("Le journal garde qui a créé une formule, et l'ancien prix quand il change")
    void auditsPlans() throws Exception {
        call(json(put(PLANS + "/" + plan), plan("Mensuel", 30, "1500", true)), bearerFor(Roles.ADMIN_COMMERCIAL))
                .andExpect(status().isOk());
        call(get("/api/v1/admin/audit-log?type=PLAN"), bearerFor(Roles.SUPER_ADMIN)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("UPDATE"))
                .andExpect(jsonPath("$.content[0].subjectId").value(plan))
                .andExpect(jsonPath("$.content[0].detail").value("Prix (FCFA) : 1000 → 1500"))
                .andExpect(jsonPath("$.content[1].action").value("CREATE"))
                .andExpect(jsonPath("$.content[1].subjectId").value(plan));
    }

    @Test
    @DisplayName("Un paiement en attente n'ouvre rien ; confirmé, il ouvre Premium une seule fois")
    void activatesOnceConfirmed() throws Exception {
        Purchase purchase = buy();
        assertStatus(purchase, "EN_ATTENTE");
        assertPremium(false);
        // Une notification ne suffit pas : le prestataire n'a encore rien encaissé.
        notifyPayment(purchase).andExpect(status().isNoContent());
        assertThat(payments.checkPending()).isZero();
        assertPremium(false);

        mvc.perform(get(purchase.url)).andExpect(status().isOk())
                .andExpect(content().string(containsString("aucun argent")));
        mvc.perform(post(purchase.url).param("issue", "PAID")).andExpect(status().isSeeOther())
                .andExpect(header().string("Location", "/premium/?paiement=" + purchase.reference));
        assertStatus(purchase, "CONFIRME");
        assertPremium(true);
        Instant end = endOfPremium();
        assertThat(Duration.between(Instant.now(), end)).isBetween(Duration.ofDays(29), Duration.ofDays(30));

        for (int i = 0; i < 3; i++) {
            notifyPayment(purchase).andExpect(status().isNoContent());
        }
        mvc.perform(post(purchase.url).param("issue", "FAILED")).andExpect(status().isSeeOther());
        payments.checkPending();
        assertThat(endOfPremium()).isEqualTo(end);
        assertStatus(purchase, "CONFIRME");
    }

    @Test
    @DisplayName("Des notifications simultanées, pour deux achats, donnent deux périodes qui se suivent")
    void extendsUnderConcurrency() throws Exception {
        List<Purchase> purchases = List.of(buy(), buy());
        purchases.forEach(purchase -> complete(purchase, State.PAID, purchase.reference, "1000", "XOF"));
        Callable<Object> first = () -> notifyPayment(purchases.getFirst()).andExpect(status().isNoContent());
        Callable<Object> second = () -> notifyPayment(purchases.getLast()).andExpect(status().isNoContent());
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (var result : pool.invokeAll(List.of(first, second, first, second, first, second))) {
                result.get();
            }
        }
        assertThat(Duration.between(Instant.now(), endOfPremium())).isBetween(Duration.ofDays(59), Duration.ofDays(60));
        assertThat(jdbc.queryForObject("select count(distinct starts_at) from premium_subscription", Integer.class))
                .isEqualTo(2);
    }

    @Test
    @DisplayName("Montant, devise ou référence différents de la commande : rien ne s'ouvre")
    void refusesMismatch() throws Exception {
        Purchase purchase = buy();
        complete(purchase, State.PAID, purchase.reference, "999", "XOF");
        notifyPayment(purchase).andExpect(status().isNoContent());
        complete(purchase, State.PAID, purchase.reference, "1000", "EUR");
        notifyPayment(purchase).andExpect(status().isNoContent());
        complete(purchase, State.PAID, "JK-AUTRE", "1000", "XOF");
        notifyPayment(purchase).andExpect(status().isNoContent());
        assertStatus(purchase, "EN_ATTENTE");
        assertPremium(false);
    }

    @Test
    @DisplayName("Une notification perdue est rattrapée ; sans issue après un jour, le paiement expire")
    void reconciles() throws Exception {
        Purchase paid = buy();
        complete(paid, State.PAID, paid.reference, "1000", "XOF");
        Purchase refused = buy();
        complete(refused, State.FAILED, null, null, null);
        Purchase forgotten = buy();
        assertThat(payments.checkPending()).isEqualTo(1);
        assertStatus(paid, "CONFIRME");
        assertStatus(refused, "ECHOUE");
        assertStatus(forgotten, "EN_ATTENTE");

        jdbc.update("update payment set created_at = now() - interval '25 hours' where reference = ?",
                forgotten.reference);
        payments.checkPending();
        assertStatus(forgotten, "EXPIRE");
        // L'argent est finalement arrivé : l'acheteur reçoit ce qu'il a payé.
        complete(forgotten, State.PAID, forgotten.reference, "1000", "XOF");
        notifyPayment(forgotten).andExpect(status().isNoContent());
        assertStatus(forgotten, "CONFIRME");
    }

    @Test
    @DisplayName("L'abonnement s'arrête à sa date de fin, sans traitement")
    void expires() throws Exception {
        Purchase purchase = buy();
        mvc.perform(post(purchase.url).param("issue", "PAID"));
        assertPremium(true);
        jdbc.update("update premium_subscription set starts_at = now() - interval '30 days', ends_at = now()");
        assertPremium(false);
    }

    @Test
    @DisplayName("Compte supprimé : la trace du paiement reste sans la personne, et une confirmation tardive ne casse rien")
    void survivesAccountDeletion() throws Exception {
        Purchase purchase = buy();
        call(json(post("/api/v1/candidate/account/deletion"), "{\"password\": \"" + ADMIN_PASSWORD + "\"}"), bearer)
                .andExpect(status().isNoContent());
        complete(purchase, State.PAID, purchase.reference, "1000", "XOF");
        notifyPayment(purchase).andExpect(status().isNoContent());
        assertThat(jdbc.queryForMap("select user_id, status from payment where reference = ?", purchase.reference))
                .containsEntry("user_id", null).containsEntry("status", "CONFIRME");
    }

    @Test
    @DisplayName("Formule retirée, prix périmé, trop d'essais ou paiement d'un autre : refusé")
    void refusesInvalidPurchases() throws Exception {
        purchase("999").andExpect(status().isConflict());
        String admin = bearerFor(Roles.SUPER_ADMIN);
        Purchase purchase = buy();
        call(get(PREMIUM + "/payments/" + purchase.reference), candidateBearer()).andExpect(status().isNotFound());
        for (int i = 0; i < 9; i++) {
            purchase("1000").andExpect(status().isCreated());
        }
        purchase("1000").andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));

        call(json(put(PLANS + "/" + plan), plan("Mensuel", 60, "2000", false)), admin).andExpect(status().isOk());
        purchase("2000").andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/public/premium/plans"))
                .andExpect(jsonPath("$.content[*].id", not(hasItem(plan))));
        call(get(PREMIUM), bearer).andExpect(jsonPath("$.onSale").value(false));
        // L'achat commencé avant garde son prix et sa durée.
        mvc.perform(post(purchase.url).param("issue", "PAID"));
        assertThat(Duration.between(Instant.now(), endOfPremium())).isLessThanOrEqualTo(Duration.ofDays(30));
    }

    @Test
    void managesPlans() throws Exception {
        String commercial = bearerFor(Roles.ADMIN_COMMERCIAL);
        mvc.perform(get("/api/v1/public/premium/plans")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].price").value(1000))
                .andExpect(jsonPath("$.content[0].currency").value("XOF"));
        call(get(PLANS), commercial).andExpect(jsonPath("$.content[0].id").value(plan));
        for (String price : List.of("0", "-5", "1000.5", "null", "99999999")) {
            call(json(post(PLANS), plan("Faux", 30, price, true)), commercial).andExpect(status().isBadRequest());
        }
        call(json(post(PLANS), plan(" ", 30, "1000", true)), commercial).andExpect(status().isBadRequest());
        call(json(post(PLANS), plan("Faux", 0, "1000", true)), commercial).andExpect(status().isBadRequest());

        call(get(PLANS), bearerFor(Roles.ADMIN_RECRUITMENT)).andExpect(status().isForbidden());
        call(get(PLANS), bearer).andExpect(status().isForbidden());
        call(get(PREMIUM), commercial).andExpect(status().isForbidden());
        assertUnauthenticated(mvc.perform(get(PREMIUM)));
        assertUnauthenticated(mvc.perform(json(post(PREMIUM + "/payments"), "{}")));
    }

    @Test
    void refusesUnreadableNotifications() throws Exception {
        mvc.perform(post(NOTIFICATIONS).content("autre chose")).andExpect(status().isBadRequest());
        mvc.perform(post(NOTIFICATIONS).content("JK-INCONNUE")).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/public/payments/notifications/inconnu").content("JK-A"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("La page d'achat s'ouvre sans compte")
    void servesSite() throws Exception {
        mvc.perform(get("/premium")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/premium/")).andExpect(forwardedUrl("/premium/index.html"));
        mvc.perform(get("/premium/index.html")).andExpect(status().isOk());
        mvc.perform(get("/premium/premium.js")).andExpect(status().isOk());
    }

    private record Purchase(String reference, String url) {
    }

    private ResultActions purchase(String price) throws Exception {
        return call(json(post(PREMIUM + "/payments"),
                "{\"planId\": \"" + plan + "\", \"price\": " + price + ", \"method\": \"MOOV_MONEY\"}"), bearer);
    }

    private Purchase buy() throws Exception {
        ResultActions created = purchase("1000").andExpect(status().isCreated());
        return new Purchase(read(created, "$.reference"), read(created, "$.checkoutUrl"));
    }

    private void complete(Purchase purchase, State state, String reference, String amount, String currency) {
        provider.complete(purchase.url.substring(purchase.url.lastIndexOf('/') + 1),
                new Transaction(state, reference, amount == null ? null : new BigDecimal(amount), currency));
    }

    @Test
    @DisplayName("Le moyen de paiement est obligatoire, choisi dans la liste publique, et gardé avec le paiement")
    void asksForMethod() throws Exception {
        mvc.perform(get("/api/v1/public/premium/payment-methods")).andExpect(status().isOk())
                .andExpect(jsonPath("$", contains("ORANGE_MONEY", "MOOV_MONEY", "CORIS_MONEY", "WAVE")));
        for (String method : List.of("", ", \"method\": \"CHEQUE\"")) {
            call(json(post(PREMIUM + "/payments"),
                    "{\"planId\": \"" + plan + "\", \"price\": 1000" + method + "}"), bearer)
                    .andExpect(status().isBadRequest());
        }
        Purchase purchase = buy();
        assertThat(jdbc.queryForObject("select method from payment where reference = ?", String.class,
                purchase.reference)).isEqualTo("MOOV_MONEY");
    }

    @Test
    @DisplayName("L'acheteur revoit ses paiements, avec la formule et la période ; ceux d'un autre restent cachés")
    void listsPurchases() throws Exception {
        Purchase first = buy();
        mvc.perform(post(first.url).param("issue", "PAID"));
        Purchase second = buy();
        assertThat(second.reference).matches("JK-PAY-\\d{8}-[2-9A-HJ-NP-Z]{8}");
        call(get(PREMIUM + "/payments?sort=amount"), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].reference", contains(second.reference, first.reference)))
                .andExpect(jsonPath("$.content[0].status").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.content[0].endsAt").value(nullValue()))
                .andExpect(jsonPath("$.content[1].planFr").value("Mensuel"))
                .andExpect(jsonPath("$.content[1].method").value("MOOV_MONEY"))
                .andExpect(jsonPath("$.content[1].endsAt").value(endOfPremium().toString()));
        call(get(PREMIUM + "/payments/" + first.reference), bearer).andExpect(jsonPath("$.amount").value(1000))
                .andExpect(jsonPath("$.startsAt").isNotEmpty());
        call(get(PREMIUM + "/payments"), candidateBearer()).andExpect(jsonPath("$.content").isEmpty());
        assertUnauthenticated(mvc.perform(get(PREMIUM + "/payments")));
    }

    private ResultActions notifyPayment(Purchase purchase) throws Exception {
        return mvc.perform(post(NOTIFICATIONS).content(purchase.reference));
    }

    private void assertStatus(Purchase purchase, String expected) throws Exception {
        call(get(PREMIUM + "/payments/" + purchase.reference), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expected));
    }

    private void assertPremium(boolean expected) throws Exception {
        call(get(PREMIUM), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(expected))
                .andExpect(jsonPath("$.onSale").value(true));
    }

    private Instant endOfPremium() throws Exception {
        return Instant.parse(read(call(get(PREMIUM), bearer), "$.until"));
    }

    private static String plan(String name, int days, String price, boolean active) {
        return "{\"nameFr\": \"%s\", \"nameEn\": \"Monthly\", \"durationDays\": %d, \"price\": %s, \"active\": %b}"
                .formatted(name, days, price, active);
    }
}
