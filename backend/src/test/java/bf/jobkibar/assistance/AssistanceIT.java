package bf.jobkibar.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.assistance.simulator.SimulatedWriter;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** Limite de trois lettres par mois dans les tests. */
class AssistanceIT extends IntegrationTest {

    private static final String ASSISTANCE = "/api/v1/candidate/assistance";

    private String email;
    private String bearer;
    private String noticeId;

    @BeforeEach
    void prepare() throws Exception {
        bearer = candidateBearer();
        email = jdbc.queryForObject("select email from app_user where account_type = 'CANDIDATE' "
                + "order by created_at desc limit 1", String.class);
        noticeId = insertNotice("Comptable", "PUBLIE", "null");
        jdbc.update("delete from assistance_spending");
    }

    @AfterEach
    void cleanUp() {
        deleteInsertedNotices();
        jdbc.update("delete from assistance_spending");
    }

    private ResultActions consent() throws Exception {
        return call(json(put(ASSISTANCE + "/consent"), "{\"textVersion\": \"essai-1\"}"), bearer);
    }

    private ResultActions write(String notice, String language, String style, String cv) throws Exception {
        return call(json(post(ASSISTANCE + "/letters"), "{\"noticeId\": \"" + notice + "\", \"language\": \"" + language
                + "\", \"style\": \"" + style + "\", \"cv\": \"" + cv + "\"}"), bearer);
    }

    private ResultActions write() throws Exception {
        return write(noticeId, "FR", "CLASSIQUE", "Comptable pendant cinq ans");
    }

    private ResultActions state() throws Exception {
        return call(get(ASSISTANCE), bearer).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un abonné qui a donné son accord reçoit sa lettre, dans la limite du mois")
    void writesLetters() throws Exception {
        makePremium(email);
        state().andExpect(jsonPath("$.open").value(true)).andExpect(jsonPath("$.consent").value(false))
                .andExpect(jsonPath("$.recipientFr", containsString("simulateur")))
                .andExpect(jsonPath("$.letterLimit").value(3)).andExpect(jsonPath("$.lettersUsed").value(0));
        consent().andExpect(status().isNoContent());

        write().andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("Candidature au poste : Comptable"))
                .andExpect(jsonPath("$.body", containsString("Madame, Monsieur,\n\n")))
                .andExpect(jsonPath("$.missing", hasSize(1)))
                .andExpect(jsonPath("$.lettersUsed").value(1));
        write(noticeId, "EN", "MODERNE", "Accountant").andExpect(status().isOk())
                .andExpect(jsonPath("$.body", containsString("Dear Hiring Manager")));
        write(noticeId, "FR", "CONCIS", "Comptable").andExpect(status().isOk())
                .andExpect(jsonPath("$.lettersUsed").value(3));
        write().andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
        state().andExpect(jsonPath("$.consent").value(true)).andExpect(jsonPath("$.lettersUsed").value(3));

        assertThat(jdbc.queryForObject("select cost_micros from assistance_spending", Long.class))
                .isEqualTo(3 * SimulatedWriter.COST_MICROS);

        // Le mois suivant, tout est de nouveau disponible.
        jdbc.update("update assistance_usage set month = month - interval '1 month'");
        write().andExpect(status().isOk()).andExpect(jsonPath("$.lettersUsed").value(1));
    }

    @Test
    @DisplayName("Ni sans abonnement, ni sans accord, ni après son retrait ; rien n'est alors compté")
    void requiresPremiumAndConsent() throws Exception {
        consent().andExpect(status().isNoContent());
        write().andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PREMIUM_REQUIRED"));

        makePremium(email);
        call(delete(ASSISTANCE + "/consent"), bearer).andExpect(status().isNoContent());
        write().andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select withdrawn_at is not null from assistance_consent where user_id = "
                + "(select id from app_user where email = ?)", Boolean.class, email)).isTrue();

        consent().andExpect(status().isNoContent());
        // L'accord vaut pour un prestataire précis.
        jdbc.update("update assistance_consent set provider = 'autre'");
        state().andExpect(jsonPath("$.consent").value(false)).andExpect(jsonPath("$.lettersUsed").value(0));
        write().andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Le plafond de dépense ferme l'aide à tous")
    void stopsAtBudget() throws Exception {
        makePremium(email);
        consent().andExpect(status().isNoContent());
        jdbc.update("insert into assistance_spending (month, calls, cost_micros) "
                + "values (date_trunc('month', now() at time zone 'utc')::date, 1, 20000000)");
        state().andExpect(jsonPath("$.open").value(false));
        write().andExpect(status().isServiceUnavailable());
        state().andExpect(jsonPath("$.lettersUsed").value(0));
    }

    @Test
    @DisplayName("Demandes invalides et avis non publiés refusés sans rien compter")
    void refusesInvalidRequests() throws Exception {
        makePremium(email);
        consent().andExpect(status().isNoContent());
        write(noticeId, "FR", "CLASSIQUE", " ").andExpect(status().isBadRequest());
        write(noticeId, "FR", "CLASSIQUE", "a".repeat(12_001)).andExpect(status().isBadRequest());
        write(noticeId, "FR", "LYRIQUE", "Comptable").andExpect(status().isBadRequest());
        write(UUID.randomUUID().toString(), "FR", "CLASSIQUE", "Comptable").andExpect(status().isNotFound());
        write(insertNotice("Brouillon", "BROUILLON", "null"), "FR", "CLASSIQUE", "Comptable")
                .andExpect(status().isNotFound());
        state().andExpect(jsonPath("$.lettersUsed").value(0));
    }

    private ResultActions improve(String parts) throws Exception {
        return call(json(post(ASSISTANCE + "/cv"), "{\"language\": \"FR\", \"parts\": [" + parts + "]}"), bearer);
    }

    private static String part(String id, String text) {
        return "{\"id\": \"" + id + "\", \"label\": \"Tâches\", \"text\": \"" + text + "\", \"maxLength\": 1000}";
    }

    @Test
    @DisplayName("Amélioration du CV : mêmes conditions que les lettres, limite à part")
    void improvesCv() throws Exception {
        improve(part("a", "accueil")).andExpect(status().isForbidden());
        makePremium(email);
        improve(part("a", "accueil")).andExpect(status().isConflict());
        consent().andExpect(status().isNoContent());

        improve(part("a", "accueil\\nclassement") + "," + part("b", "Caisse")).andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions", hasSize(1)))
                .andExpect(jsonPath("$.suggestions[0].id").value("a"))
                .andExpect(jsonPath("$.suggestions[0].text").value("Accueil\nClassement"))
                .andExpect(jsonPath("$.advice", hasSize(1)))
                .andExpect(jsonPath("$.limit").value(2)).andExpect(jsonPath("$.used").value(1));
        improve("").andExpect(status().isBadRequest());
        improve(part("a", "x") + "," + part("a", "y")).andExpect(status().isBadRequest());
        String full = "x".repeat(1000);
        improve(String.join(",", java.util.stream.IntStream.range(0, 10).mapToObj(i -> part("p" + i, full)).toList()))
                .andExpect(status().isBadRequest());
        improve(part("a", "x")).andExpect(status().isOk());
        improve(part("a", "x")).andExpect(status().isTooManyRequests());
        state().andExpect(jsonPath("$.cvLimit").value(2)).andExpect(jsonPath("$.cvUsed").value(2))
                .andExpect(jsonPath("$.lettersUsed").value(0));
    }

    private static String interview(String notice) {
        return "{\"noticeId\": " + notice + ", \"jobTitle\": \"Vendeur\", \"language\": \"FR\", \"cv\": \"\"}";
    }

    private ResultActions review(String answers) throws Exception {
        return call(json(post(ASSISTANCE + "/interviews/review"), "{\"interview\": " + interview("null")
                + ", \"answers\": [" + answers + "]}"), bearer);
    }

    @Test
    @DisplayName("Entretien simulé : questions pour l'offre ou le poste, puis deux bilans au plus par entretien")
    void simulatesInterviews() throws Exception {
        String answer = "{\"question\": \"Q\", \"answer\": \"R\"}";
        call(json(post(ASSISTANCE + "/interviews"), interview("null")), bearer).andExpect(status().isForbidden());
        review(answer).andExpect(status().isForbidden());
        makePremium(email);
        call(json(post(ASSISTANCE + "/interviews"), interview("null")), bearer).andExpect(status().isConflict());
        consent().andExpect(status().isNoContent());

        call(json(post(ASSISTANCE + "/interviews"), interview("null").replace("Vendeur", " ")), bearer)
                .andExpect(status().isBadRequest());
        call(json(post(ASSISTANCE + "/interviews"), interview("\"" + noticeId + "\"")), bearer)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[1].question", containsString("Comptable")))
                .andExpect(jsonPath("$.limit").value(1)).andExpect(jsonPath("$.used").value(1));
        call(json(post(ASSISTANCE + "/interviews"), interview("null")), bearer)
                .andExpect(status().isTooManyRequests());

        review("").andExpect(status().isBadRequest());
        review("{\"question\": \"Q\", \"answer\": \" \"}").andExpect(status().isBadRequest());
        review(answer).andExpect(status().isOk()).andExpect(jsonPath("$.comments", hasSize(1)))
                .andExpect(jsonPath("$.comments[0].number").value(1)).andExpect(jsonPath("$.oral", hasSize(1)))
                .andExpect(jsonPath("$.limit").value(2)).andExpect(jsonPath("$.used").value(1));
        review(answer).andExpect(status().isOk());
        review(answer).andExpect(status().isTooManyRequests());
        state().andExpect(jsonPath("$.interviewLimit").value(1)).andExpect(jsonPath("$.interviewsUsed").value(1))
                .andExpect(jsonPath("$.interviewReviewLimit").value(2))
                .andExpect(jsonPath("$.interviewReviewsUsed").value(2));
    }

    @Test
    @DisplayName("Un accord donné sur un texte plus ancien, moins complet, est redemandé")
    void asksConsentAgainAfterTextChange() throws Exception {
        call(json(put(ASSISTANCE + "/consent"), "{\"textVersion\": \"2026-12-31\"}"), bearer)
                .andExpect(status().isNoContent());
        state().andExpect(jsonPath("$.consent").value(false));
        call(json(put(ASSISTANCE + "/consent"), "{\"textVersion\": \"2026-12-31-2\"}"), bearer)
                .andExpect(status().isNoContent());
        state().andExpect(jsonPath("$.consent").value(true));
    }

    @Test
    @DisplayName("Réservé aux candidats connectés")
    void protectsRoutes() throws Exception {
        mvc.perform(get("/api/v1/public/assistance")).andExpect(status().isOk())
                .andExpect(jsonPath("$.letters").value(true)).andExpect(jsonPath("$.cv").value(true)).andExpect(jsonPath("$.interviews").value(true));
        assertUnauthenticated(mvc.perform(get(ASSISTANCE)));
        assertUnauthenticated(mvc.perform(json(post(ASSISTANCE + "/letters"), "{}")));
        call(get(ASSISTANCE), bearerFor(Roles.SUPER_ADMIN)).andExpect(status().isForbidden());
    }
}
