package bf.jobkibar.candidacy;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class CandidacyIT extends IntegrationTest {

    private static final String APPLICATIONS = "/api/v1/candidate/applications";

    private String email;
    private String bearer;
    private String noticeId;

    @BeforeEach
    void prepare() throws Exception {
        bearer = candidateBearer();
        email = jdbc.queryForObject("select email from app_user where account_type = 'CANDIDATE' "
                + "order by created_at desc limit 1", String.class);
        noticeId = insertNotice("Avis suivi", "PUBLIE", "null");
    }

    @AfterEach
    void cleanUp() {
        deleteInsertedNotices();
    }

    private ResultActions save(String notice, String status, Object date, String note) throws Exception {
        return call(json(put(APPLICATIONS + "/" + notice), "{\"status\": \"" + status + "\", \"date\": "
                + (date == null ? "null" : "\"" + date + "\"") + ", \"note\": \"" + note + "\"}"), bearer);
    }

    private ResultActions list() throws Exception {
        return call(get(APPLICATIONS), bearer).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Chaque étape garde sa date ; revenir en arrière efface les suivantes")
    void followsSteps() throws Exception {
        makePremium(email);
        LocalDate today = LocalDate.now();
        save(noticeId, "A_ENVOYER", null, "  CV à refaire ").andExpect(status().isNoContent());
        list().andExpect(jsonPath("$.editable").value(true))
                .andExpect(jsonPath("$.applications[0].noticeId").value(noticeId))
                .andExpect(jsonPath("$.applications[0].title").value("Avis suivi"))
                .andExpect(jsonPath("$.applications[0].open").value(true))
                .andExpect(jsonPath("$.applications[0].note").value("CV à refaire"));

        save(noticeId, "ENVOYEE", today.minusDays(4), "").andExpect(status().isNoContent());
        save(noticeId, "ENTRETIEN", today.plusDays(6), "").andExpect(status().isNoContent());
        save(noticeId, "ACCEPTEE", today, "").andExpect(status().isNoContent());
        list().andExpect(jsonPath("$.applications", hasSize(1)))
                .andExpect(jsonPath("$.applications[0].status").value("ACCEPTEE"))
                .andExpect(jsonPath("$.applications[0].sentOn").value(today.minusDays(4).toString()))
                .andExpect(jsonPath("$.applications[0].interviewOn").value(today.plusDays(6).toString()))
                .andExpect(jsonPath("$.applications[0].answeredOn").value(today.toString()))
                .andExpect(jsonPath("$.applications[0].note").isEmpty());

        save(noticeId, "ENVOYEE", today.minusDays(3), "").andExpect(status().isNoContent());
        list().andExpect(jsonPath("$.applications[0].sentOn").value(today.minusDays(3).toString()))
                .andExpect(jsonPath("$.applications[0].interviewOn").isEmpty())
                .andExpect(jsonPath("$.applications[0].answeredOn").isEmpty());
    }

    @Test
    @DisplayName("Réservé à Premium, mais lisible et effaçable après la fin de l'abonnement")
    void requiresPremium() throws Exception {
        save(noticeId, "A_ENVOYER", null, "").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PREMIUM_REQUIRED"));
        list().andExpect(jsonPath("$.editable").value(false)).andExpect(jsonPath("$.applications", hasSize(0)));

        makePremium(email);
        save(noticeId, "A_ENVOYER", null, "").andExpect(status().isNoContent());
        jdbc.update("update premium_subscription set starts_at = now() - interval '2 days', "
                + "ends_at = now() - interval '1 day' where user_id = (select id from app_user where email = ?)", email);
        save(noticeId, "ENVOYEE", LocalDate.now(), "").andExpect(status().isForbidden());
        list().andExpect(jsonPath("$.editable").value(false)).andExpect(jsonPath("$.applications", hasSize(1)));
        call(delete(APPLICATIONS + "/" + noticeId), bearer).andExpect(status().isNoContent());
        list().andExpect(jsonPath("$.applications", hasSize(0)));
    }

    @Test
    @DisplayName("Un avis retiré reste dans le suivi et se met à jour ; il ne peut plus y entrer")
    void survivesTheNotice() throws Exception {
        makePremium(email);
        save(noticeId, "ENVOYEE", LocalDate.now(), "").andExpect(status().isNoContent());
        jdbc.update("update recruitment_notice set status = 'SUSPENDU' where id = ?", UUID.fromString(noticeId));
        save(noticeId, "REFUSEE", LocalDate.now(), "").andExpect(status().isNoContent());
        list().andExpect(jsonPath("$.applications[0].open").value(false))
                .andExpect(jsonPath("$.applications[0].title").value("Avis suivi"))
                .andExpect(jsonPath("$.applications[0].status").value("REFUSEE"));

        call(delete(APPLICATIONS + "/" + noticeId), bearer).andExpect(status().isNoContent());
        save(noticeId, "ENVOYEE", LocalDate.now(), "").andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("La date est obligatoire et ne peut être future que pour un entretien")
    void checksDates() throws Exception {
        makePremium(email);
        save(noticeId, "ENVOYEE", null, "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("date"));
        for (String status : new String[] {"ENVOYEE", "ACCEPTEE", "REFUSEE"}) {
            save(noticeId, status, LocalDate.now().plusDays(3), "").andExpect(status().isBadRequest());
        }
        save(noticeId, "A_ENVOYER", null, "x".repeat(1001)).andExpect(status().isBadRequest());
        list().andExpect(jsonPath("$.applications", hasSize(0)));
    }

    @Test
    @DisplayName("Chacun ne voit que ses candidatures, et il faut un compte candidat")
    void isPrivate() throws Exception {
        makePremium(email);
        save(noticeId, "A_ENVOYER", null, "privé").andExpect(status().isNoContent());
        String other = candidateBearer();
        call(get(APPLICATIONS), other).andExpect(jsonPath("$.applications", hasSize(0)));
        call(delete(APPLICATIONS + "/" + noticeId), other).andExpect(status().isNoContent());
        list().andExpect(jsonPath("$.applications", hasSize(1)));

        assertUnauthenticated(mvc.perform(get(APPLICATIONS)));
        call(get(APPLICATIONS), bearerFor(Roles.SUPER_ADMIN)).andExpect(status().isForbidden());
    }
}
