package bf.jobkibar.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.payment.application.DepositService;
import bf.jobkibar.payment.application.PaymentService;
import bf.jobkibar.support.IntegrationTest;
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
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

/** Achat par dépôt direct, du numéro réglé dans l'administration à la validation. */
class DepositIT extends IntegrationTest {

    private static final String PREMIUM = "/api/v1/candidate/premium";
    private static final String ACCOUNTS = "/api/v1/admin/premium/deposit-accounts";
    private static final String DEPOSITS = "/api/v1/admin/premium/deposits";
    private static final String OPTIONS = "/api/v1/public/premium/deposits";
    private static final String PHONE = "+22670000001";
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};

    @Autowired
    private DepositService deposits;
    @Autowired
    private PaymentService payments;

    private String superAdmin;
    private String commercial;
    private String bearer;
    private String plan;
    private String account;

    @BeforeEach
    void prepare() throws Exception {
        cleanUp();
        superAdmin = bearerFor(Roles.SUPER_ADMIN);
        commercial = bearerFor(Roles.ADMIN_COMMERCIAL);
        bearer = candidateBearer();
        plan = jdbc.queryForObject("""
                insert into premium_plan (name_fr, name_en, duration_days, price, active)
                values ('1 mois', '1 month', 30, 500, true) returning id::text
                """, String.class);
        account = read(account(superAdmin, "BF", "ORANGE_MONEY", "70 00 00 00", true).andExpect(status().isCreated()),
                "$.id");
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from premium_subscription");
        jdbc.update("delete from payment");
        jdbc.update("delete from premium_plan");
        jdbc.update("delete from deposit_account");
    }

    @Test
    @DisplayName("Dépôt déclaré puis validé : Premium s'ouvre une fois, la capture disparaît, l'action est au journal")
    void opensPremiumOnceValidated() throws Exception {
        String reference = order();
        call(get(PREMIUM + "/payments/" + reference), bearer)
                .andExpect(jsonPath("$.status").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.deposit.status").value("ATTENDU"))
                .andExpect(jsonPath("$.deposit.accountNumber").value("70 00 00 00"))
                .andExpect(jsonPath("$.deposit.accountHolder").value("JobKibar"));
        listed("A_VERIFIER").andExpect(jsonPath("$.content", hasSize(0)));

        declare(reference, " PP261230.1403. c12345 ", JPEG).andExpect(status().isOk())
                .andExpect(jsonPath("$.deposit.status").value("A_VERIFIER"));
        assertPremium(false);
        assertThat(payments.checkPending()).isZero();
        String id = read(listed("A_VERIFIER")
                .andExpect(jsonPath("$.content[0].transactionId").value("PP261230.1403.c12345"))
                .andExpect(jsonPath("$.content[0].senderPhone").value(PHONE))
                .andExpect(jsonPath("$.content[0].hasProof").value(true))
                .andExpect(jsonPath("$.content[0].plan").value("1 mois")), "$.content[0].id");
        call(get(DEPOSITS + "/" + id + "/proof"), commercial).andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg")).andExpect(content().bytes(JPEG));

        // Deux administrateurs valident en même temps : une seule période.
        Callable<Integer> validation = () -> call(post(DEPOSITS + "/" + id + "/validation"), commercial)
                .andReturn().getResponse().getStatus();
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Integer> answers = List.of(pool.submit(validation), pool.submit(validation)).stream().map(result -> {
                try {
                    return result.get();
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            }).toList();
            assertThat(answers).containsExactlyInAnyOrder(204, 409);
        }
        assertPremium(true);
        call(get(PREMIUM + "/payments/" + reference), bearer).andExpect(jsonPath("$.status").value("CONFIRME"))
                .andExpect(jsonPath("$.deposit.status").value("VALIDE")).andExpect(jsonPath("$.endsAt").isNotEmpty());
        refuse(id, "Trop tard").andExpect(status().isConflict());
        call(get(DEPOSITS + "/" + id + "/proof"), commercial).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from deposit_sender where proof is not null", Integer.class)).isZero();
        call(get("/api/v1/admin/audit-log?type=PAYMENT"), superAdmin)
                .andExpect(jsonPath("$.content[0].action").value("VALIDATE_DEPOSIT"))
                .andExpect(jsonPath("$.content[0].subjectLabel").value(reference))
                .andExpect(jsonPath("$.content[0].detail")
                        .value("Orange Money, 500 FCFA, transaction PP261230.1403.c12345"));
    }

    @Test
    @DisplayName("Refusé : la personne lit le motif, est prévenue, puis corrige sa déclaration")
    void letsCorrectAfterRefusal() throws Exception {
        String reference = order();
        declare(reference, "PP1111.2222", JPEG).andExpect(status().isOk());
        declare(reference, "PP1111.3333", JPEG).andExpect(status().isConflict());
        call(json(post(DEPOSITS + "/" + pending() + "/refusal"), "{\"reason\": \" \"}"), commercial)
                .andExpect(status().isBadRequest());
        refuse(pending(), "Transaction introuvable sur le relevé.").andExpect(status().isNoContent());

        call(get(PREMIUM + "/payments/" + reference), bearer).andExpect(jsonPath("$.status").value("ECHOUE"))
                .andExpect(jsonPath("$.deposit.refusalReason").value("Transaction introuvable sur le relevé."));
        call(get("/api/v1/candidate/notifications"), bearer)
                .andExpect(jsonPath("$.notifications[*].type", hasItem("DEPOT_REFUSE")));

        declare(reference, "PP1111.2223", JPEG).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.deposit.refusalReason").value(nullValue()));
        call(get("/api/v1/candidate/notifications"), bearer)
                .andExpect(jsonPath("$.notifications[*].type", not(hasItem("DEPOT_REFUSE"))));
        listed("A_VERIFIER").andExpect(jsonPath("$.content[0].declarations").value(2));
        validate(pending()).andExpect(status().isNoContent());
        assertPremium(true);

        String stubborn = order();
        for (int i = 0; i < 5; i++) {
            declare(stubborn, "PP9999.000" + i, JPEG).andExpect(status().isOk());
            refuse(pending(), "Introuvable.").andExpect(status().isNoContent());
        }
        declare(stubborn, "PP9999.0009", JPEG).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Une transaction ne sert qu'une fois, même écrite autrement par une autre personne ou chez un autre opérateur")
    void refusesReusedTransaction() throws Exception {
        declare(order(), "PP261230.1403.C12O45", JPEG).andExpect(status().isOk());
        String first = pending();
        String second = order();
        bearerOfSomeoneElse(() -> declare(order(), "PP261230.1403.C12O45", JPEG).andExpect(status().isConflict()));
        declare(second, "pp261230-1403-c12045", JPEG).andExpect(status().isConflict());
        validate(first).andExpect(status().isNoContent());
        declare(second, "PP261230.1403.C12045", JPEG).andExpect(status().isConflict());
        account = read(account(superAdmin, "BF", "WAVE", "76 00 00 00", true).andExpect(status().isCreated()), "$.id");
        declare(order(), "PP261230.1403.C12045", JPEG).andExpect(status().isConflict());
        // La base refuse aussi, quel que soit le code appelant.
        assertThat(jdbc.queryForObject("select transaction_key from deposit where id = ?::uuid", String.class, first))
                .isEqualTo("PP2612301403C12045");
    }

    @Test
    @DisplayName("Déclaration incomplète, fichier qui n'est pas une capture ou dépôt d'un autre : refusé")
    void checksDeclaration() throws Exception {
        String reference = order();
        declare(reference, "bonjour", JPEG).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("transactionId"));
        declare(reference, "PP1111.2222", "%PDF-1.7".getBytes()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("proof"));
        declare(reference, "PP1111.2222", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("proof"));
        byte[] heavy = new byte[900_001];
        System.arraycopy(JPEG, 0, heavy, 0, 3);
        declare(reference, "PP1111.2222", heavy).andExpect(status().isBadRequest());
        call(declaration(reference, "PP1111.2222", JPEG).param("senderPhone", "70000001"), bearer)
                .andExpect(status().isBadRequest());
        bearerOfSomeoneElse(() -> declare(reference, "PP1111.2222", JPEG).andExpect(status().isNotFound()));
        assertUnauthenticated(mvc.perform(declaration(reference, "PP1111.2222", JPEG).param("senderPhone", PHONE)));
        call(json(post(PREMIUM + "/deposits"), "{\"planId\": \"%s\", \"price\": 1, \"accountId\": \"%s\"}"
                .formatted(plan, account)), bearer).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Sans déclaration, la demande expire après 7 jours ; un dépôt à vérifier n'expire jamais")
    void closesForgottenOrders() throws Exception {
        String forgotten = order();
        String declared = order();
        declare(declared, "PP1111.2222", JPEG).andExpect(status().isOk());
        jdbc.update("update payment set created_at = now() - interval '6 days'");
        payments.checkPending();
        deposits.closeForgotten();
        assertStatus(forgotten, "EN_ATTENTE");
        jdbc.update("update payment set created_at = now() - interval '8 days'");
        deposits.closeForgotten();
        assertStatus(forgotten, "EXPIRE");
        assertStatus(declared, "EN_ATTENTE");
        declare(forgotten, "PP1111.3333", JPEG).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Compte supprimé : téléphone et capture partent avec lui, le dépôt reste à traiter")
    void erasesSender() throws Exception {
        declare(order(), "PP1111.2222", JPEG).andExpect(status().isOk());
        call(json(post("/api/v1/candidate/account/deletion"), "{\"password\": \"" + ADMIN_PASSWORD + "\"}"), bearer)
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from deposit_sender", Integer.class)).isZero();
        listed("A_VERIFIER").andExpect(jsonPath("$.content[0].senderPhone").value(nullValue()))
                .andExpect(jsonPath("$.content[0].buyerEmail").value(nullValue()))
                .andExpect(jsonPath("$.content[0].hasProof").value(false));
        validate(pending()).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Seul un numéro actif, d'un pays couvert et d'un opérateur autorisé, est proposé, sans être révélé")
    void offersOpenAccountsOnly() throws Exception {
        account(superAdmin, "ML", "WAVE", "+223 70 00 00 00", true).andExpect(status().isCreated());
        account(superAdmin, "BF", "CORIS_MONEY", "70 00 00 01", true).andExpect(status().isCreated());
        account(superAdmin, "NE", "ORANGE_MONEY", "90 00 00 00", false).andExpect(status().isCreated());
        mvc.perform(get(OPTIONS)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].countryCode", contains("BF", "BF", "ML")))
                .andExpect(jsonPath("$[*].method", contains("ORANGE_MONEY", "CORIS_MONEY", "WAVE")))
                .andExpect(content().string(not(containsString("70 00"))));

        account(superAdmin, "BF", "ORANGE_MONEY", "71 00 00 00", true).andExpect(status().isConflict());
        account(superAdmin, "BF", "WAVE", "appelez-moi", true).andExpect(status().isBadRequest());
        jdbc.update("update platform_settings set wave_enabled = false");
        try {
            mvc.perform(get(OPTIONS)).andExpect(jsonPath("$[*].countryCode", contains("BF", "BF")));
            call(get(ACCOUNTS), commercial).andExpect(jsonPath("$[2].active").value(true))
                    .andExpect(jsonPath("$[2].open").value(false));
        } finally {
            jdbc.update("update platform_settings set wave_enabled = true");
        }

        String reference = order();
        call(json(put(ACCOUNTS + "/" + account), accountBody("BF", "ORANGE_MONEY", "72 00 00 00", false)), superAdmin)
                .andExpect(status().isOk());
        call(json(post(PREMIUM + "/deposits"), orderBody()), bearer).andExpect(status().isNotFound());
        // La demande commencée garde le numéro montré.
        call(get(PREMIUM + "/payments/" + reference), bearer)
                .andExpect(jsonPath("$.deposit.accountNumber").value("70 00 00 00"));
        call(get("/api/v1/admin/audit-log?type=DEPOSIT_ACCOUNT"), superAdmin)
                .andExpect(jsonPath("$.content[0].detail").value("Numéro : 70 00 00 00 → 72 00 00 00\nProposé : oui → non"));
    }

    @Test
    @DisplayName("Code USSD : le prix y est inscrit à la commande, et un réglage modifié ensuite n'y change rien")
    void givesUssdCode() throws Exception {
        assertUssd(order(), null);
        setUssd("*144*2*1*70000000*{montant}#").andExpect(status().isOk())
                .andExpect(jsonPath("$.ussdCode").value("*144*2*1*70000000*{montant}#"));
        String reference = order();
        assertUssd(reference, "*144*2*1*70000000*500#");
        for (String wrong : List.of("144*{montant}", "*144*{prix}#", "*144*{montant}*{montant}#", "tel:*144#")) {
            setUssd(wrong).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("ussdCode"));
        }
        setUssd(" *144# ").andExpect(status().isOk());
        assertUssd(order(), "*144#");
        setUssd(" ").andExpect(status().isOk());
        assertUssd(order(), null);
        assertUssd(reference, "*144*2*1*70000000*500#");
    }

    private ResultActions setUssd(String code) throws Exception {
        String body = accountBody("BF", "ORANGE_MONEY", "70 00 00 00", true).replace("}", ", \"ussdCode\": \"" + code + "\"}");
        return call(json(put(ACCOUNTS + "/" + account), body), superAdmin);
    }

    private void assertUssd(String reference, String expected) throws Exception {
        call(get(PREMIUM + "/payments/" + reference), bearer).andExpect(jsonPath("$.deposit.ussdCode").value(expected));
    }

    @Test
    @DisplayName("L'ADMIN_COMMERCIAL vérifie les dépôts mais ne change pas les numéros")
    void protectsAccounts() throws Exception {
        account(commercial, "BF", "WAVE", "70 00 00 00", true).andExpect(status().isForbidden());
        call(json(put(ACCOUNTS + "/" + account), accountBody("BF", "WAVE", "1", true)), commercial)
                .andExpect(status().isForbidden());
        for (String other : List.of(bearer, bearerFor(Roles.ADMIN_RECRUITMENT))) {
            call(get(DEPOSITS), other).andExpect(status().isForbidden());
            call(get(ACCOUNTS), other).andExpect(status().isForbidden());
        }
        declare(order(), "PP1111.2222", JPEG).andExpect(status().isOk());
        String id = pending();
        call(post(DEPOSITS + "/" + id + "/validation"), bearer).andExpect(status().isForbidden());
        call(get(DEPOSITS + "/" + id + "/proof"), bearer).andExpect(status().isForbidden());
        call(get(DEPOSITS).param("q", "pp1111-2222"), commercial).andExpect(jsonPath("$.totalElements").value(1));
        call(get(DEPOSITS).param("q", "PP7777"), commercial).andExpect(jsonPath("$.totalElements").value(0));
    }

    private interface Step {
        void run() throws Exception;
    }

    private void bearerOfSomeoneElse(Step step) throws Exception {
        String mine = bearer;
        bearer = candidateBearer();
        step.run();
        bearer = mine;
    }

    private ResultActions account(String admin, String country, String method, String number, boolean active)
            throws Exception {
        return call(json(post(ACCOUNTS), accountBody(country, method, number, active)), admin);
    }

    private static String accountBody(String country, String method, String number, boolean active) {
        return "{\"countryCode\": \"%s\", \"method\": \"%s\", \"number\": \"%s\", \"holderName\": \"JobKibar\", \"active\": %b}"
                .formatted(country, method, number, active);
    }

    private String orderBody() {
        return "{\"planId\": \"%s\", \"price\": 500, \"accountId\": \"%s\"}".formatted(plan, account);
    }

    private String order() throws Exception {
        return read(call(json(post(PREMIUM + "/deposits"), orderBody()), bearer).andExpect(status().isCreated()),
                "$.reference");
    }

    private static MockMultipartHttpServletRequestBuilder declaration(String reference, String transactionId, byte[] proof) {
        MockMultipartHttpServletRequestBuilder request = multipart(PREMIUM + "/deposits/" + reference + "/declaration");
        if (proof != null) {
            request.file("proof", proof);
        }
        return request.param("transactionId", transactionId);
    }

    private ResultActions declare(String reference, String transactionId, byte[] proof) throws Exception {
        return call(declaration(reference, transactionId, proof).param("senderPhone", PHONE), bearer);
    }

    private ResultActions listed(String status) throws Exception {
        return call(get(DEPOSITS).param("status", status), commercial).andExpect(status().isOk());
    }

    private String pending() throws Exception {
        return read(listed("A_VERIFIER"), "$.content[0].id");
    }

    private ResultActions validate(String id) throws Exception {
        return call(post(DEPOSITS + "/" + id + "/validation"), commercial);
    }

    private ResultActions refuse(String id, String reason) throws Exception {
        return call(json(post(DEPOSITS + "/" + id + "/refusal"), "{\"reason\": \"" + reason + "\"}"), commercial);
    }

    private void assertStatus(String reference, String expected) throws Exception {
        call(get(PREMIUM + "/payments/" + reference), bearer).andExpect(jsonPath("$.status").value(expected));
    }

    private void assertPremium(boolean expected) throws Exception {
        call(get(PREMIUM), bearer).andExpect(jsonPath("$.active").value(expected));
    }
}
