package bf.jobkibar.notification;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

class NotificationIT extends IntegrationTest {

    private static final String NOTIFICATIONS = "/api/v1/candidate/notifications";
    private static final String FAVORITES = "/api/v1/candidate/favorites/";
    /** Sans les notifications de l'abonnement. */
    private static final String REMINDERS = "$.notifications[?(@.type != 'PREMIUM_ACTIF')]";

    private String bearer;
    private String email;

    @BeforeEach
    void prepare() throws Exception {
        bearer = candidateBearer();
        email = jdbc.queryForObject("select email from app_user where account_type = 'CANDIDATE' "
                + "order by created_at desc limit 1", String.class);
        // L'invitation à vérifier l'adresse a son propre test.
        jdbc.update("update app_user set email_verified_at = now() where email = ?", email);
    }

    @AfterEach
    void cleanUp() {
        deleteInsertedNotices();
    }

    @Test
    @DisplayName("Les nouvelles offres des alertes actives se comptent jusqu'à leur ouverture")
    void announcesNewNotices() throws Exception {
        notifications().andExpect(jsonPath("$.unseen").value(0)).andExpect(jsonPath("$.notifications", hasSize(0)));
        insertNotice("Comptable paru avant", "PUBLIE", "null");
        search("Compta", "comptable", true);
        search("Compta bis", "comptable", true);
        search("Sans alerte", "chauffeur", false);
        String first = insertNotice("Comptable", "PUBLIE", "null");
        insertNotice("Chauffeur", "PUBLIE", "null");
        insertNotice("Comptable suspendu", "SUSPENDU", "null");
        notifications().andExpect(jsonPath("$.unseen").value(1))
                .andExpect(jsonPath("$.notifications[0].type").value("NOUVELLE_OFFRE"))
                .andExpect(jsonPath("$.notifications[0].search.name").value("Compta"))
                .andExpect(jsonPath("$.notifications[*].notice.id", contains(first)));

        call(post(NOTIFICATIONS + "/seen"), bearer).andExpect(status().isNoContent());
        String second = insertNotice("Aide-comptable", "PUBLIE", "null");
        notifications().andExpect(jsonPath("$.unseen").value(1))
                .andExpect(jsonPath("$.notifications[*].notice.id", contains(second, first)))
                .andExpect(jsonPath("$.notifications[*].unseen", contains(true, false)));

        insertNotice("Expert-comptable", "PUBLIE", "null");
        notifications().andExpect(jsonPath("$.notifications", hasSize(1)))
                .andExpect(jsonPath("$.notifications[0].type").value("NOUVELLES_OFFRES"))
                .andExpect(jsonPath("$.notifications[0].count").value(3))
                .andExpect(jsonPath("$.notifications[0].search.name").value("Compta"));
        call(get(NOTIFICATIONS), candidateBearer())
                .andExpect(jsonPath("$.notifications[*].type", contains("ADRESSE_A_VERIFIER")));
    }

    @Test
    @DisplayName("Un organisme suivi annonce ses avis parus depuis qu'on le suit")
    void announcesFollowedOrganizations() throws Exception {
        String before = insertNotice("Avant", "PUBLIE", "null");
        UUID organization = jdbc.queryForObject("select organization_id from recruitment_notice where id = ?",
                UUID.class, UUID.fromString(before));
        call(put(FAVORITES + "organizations/" + organization), bearer).andExpect(status().isNoContent());
        notifications().andExpect(jsonPath("$.notifications", hasSize(0)));
        jdbc.update("update recruitment_notice set published_at = now() where id = ?", UUID.fromString(before));
        notifications().andExpect(jsonPath("$.notifications[*].type", contains("NOUVELLE_OFFRE")));
    }

    @Test
    @DisplayName("Un favori est rappelé trois jours avant sa date limite, sauf si le candidat ne le veut pas")
    void remindsDeadlines() throws Exception {
        String soon = insertNotice("Bientôt fini", "PUBLIE", "current_date + 3");
        String last = insertNotice("Dernier jour", "PUBLIE", "current_date");
        keep(soon, last, insertNotice("Plus tard", "PUBLIE", "current_date + 4"),
                insertNotice("Sans date", "PUBLIE", "null"));
        notifications().andExpect(jsonPath("$.unseen").value(2))
                .andExpect(jsonPath("$.notifications[*].type", contains("DATE_LIMITE", "DATE_LIMITE")))
                .andExpect(jsonPath("$.notifications[*].notice.id", contains(last, soon)));

        call(get(NOTIFICATIONS + "/settings"), bearer).andExpect(jsonPath("$.deadlineReminders").value(true))
                .andExpect(jsonPath("$.noticeUpdates").value(true));
        settings("{\"deadlineReminders\": false, \"noticeUpdates\": true, \"mutedTypes\": [], \"frequency\": \"IMMEDIATE\"}").andExpect(status().isNoContent());
        call(get(NOTIFICATIONS + "/settings"), bearer).andExpect(jsonPath("$.deadlineReminders").value(false));
        notifications().andExpect(jsonPath("$.notifications", hasSize(0)));
        settings("{\"deadlineReminders\": false}").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Le suivi rappelle l'envoi et l'entretien ; un favori déjà envoyé n'est plus rappelé")
    void remindsApplications() throws Exception {
        makePremium(email);
        String toSend = insertNotice("À envoyer", "PUBLIE", "current_date + 2");
        String sent = insertNotice("Déjà envoyée", "PUBLIE", "current_date + 2");
        String interview = insertNotice("Entretien", "PUBLIE", "null");
        keep(toSend, sent);
        track(toSend, "{\"status\": \"A_ENVOYER\"}");
        track(sent, "{\"status\": \"ENVOYEE\", \"date\": \"" + LocalDate.now() + "\"}");
        track(interview, "{\"status\": \"ENTRETIEN\", \"date\": \"" + LocalDate.now()
                + "\", \"interviewTime\": \"14:00\"}");
        // L'avis peut fermer avant l'entretien.
        jdbc.update("update recruitment_notice set status = 'EXPIRE' where id = ?", UUID.fromString(interview));
        notifications().andExpect(jsonPath(REMINDERS + ".type", contains("ENTRETIEN_PROCHE", "CANDIDATURE_A_ENVOYER")))
                .andExpect(jsonPath(REMINDERS + ".application.title", contains("Entretien", "À envoyer")))
                .andExpect(jsonPath(REMINDERS + ".application.interviewTime", contains("14:00")))
                .andExpect(jsonPath(REMINDERS + ".application.deadline",
                        contains(LocalDate.now().plusDays(2).toString())));

        track(interview, "{\"status\": \"ENTRETIEN\", \"date\": \"" + LocalDate.now().minusDays(1) + "\"}");
        notifications().andExpect(jsonPath(REMINDERS + ".type", contains("CANDIDATURE_A_ENVOYER")));

        // Sans abonnement, le favori non envoyé retrouve son rappel ordinaire.
        jdbc.update("delete from premium_subscription where user_id = (select id from app_user where email = ?)", email);
        notifications().andExpect(jsonPath(REMINDERS + ".type", contains("DATE_LIMITE")))
                .andExpect(jsonPath(REMINDERS + ".notice.id", contains(toSend)));
    }

    private void track(String notice, String body) throws Exception {
        call(json(put("/api/v1/candidate/applications/" + notice), body), bearer).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Une sorte d'offres coupée n'est plus annoncée, pour une recherche comme pour un organisme suivi")
    void mutesTypes() throws Exception {
        search("Compta", "comptable", true);
        String job = insertNotice("Comptable", "PUBLIE", "null");
        String internship = insertNotice("Stage comptable", "PUBLIE", "null");
        setType(job, "CDD");
        setType(internship, "STAGE");
        notifications().andExpect(jsonPath("$.notifications", hasSize(2)));

        settings(muting("STAGE")).andExpect(status().isNoContent());
        call(get(NOTIFICATIONS + "/settings"), bearer).andExpect(jsonPath("$.mutedTypes", contains("STAGE")))
                .andExpect(jsonPath("$.frequency").value("HEBDOMADAIRE"));
        notifications().andExpect(jsonPath("$.notifications[*].notice.id", contains(job)));

        UUID organization = jdbc.queryForObject("select organization_id from recruitment_notice where id = ?",
                UUID.class, UUID.fromString(internship));
        call(put(FAVORITES + "organizations/" + organization), bearer).andExpect(status().isNoContent());
        jdbc.update("update recruitment_notice set published_at = now() where id in (?, ?)",
                UUID.fromString(job), UUID.fromString(internship));
        notifications().andExpect(jsonPath("$.notifications[*].notice.id", contains(job)));
        settings(muting("CDD")).andExpect(status().isNoContent());
        notifications().andExpect(jsonPath("$.notifications[*].notice.id", contains(internship)));
        settings(muting("AUTRE")).andExpect(status().isBadRequest());
    }

    private static String muting(String type) {
        return """
                {"deadlineReminders": true, "noticeUpdates": true, "mutedTypes": ["%s"], "frequency": "HEBDOMADAIRE"}
                """.formatted(type);
    }

    private void setType(String notice, String type) {
        jdbc.update("update recruitment_notice set notice_type = ? where id = ?", type, UUID.fromString(notice));
    }

    @Test
    @DisplayName("Un favori corrigé puis publié de nouveau est signalé, sans passer pour une nouvelle offre")
    void tellsCorrections() throws Exception {
        search("Compta", "comptable", true);
        String notice = insertNotice("Comptable", "PUBLIE", "null");
        keep(notice);
        notifications().andExpect(jsonPath("$.notifications", hasSize(0)));

        jdbc.update("update recruitment_notice set published_at = now() where id = ?", UUID.fromString(notice));
        notifications().andExpect(jsonPath("$.notifications[*].type", contains("OFFRE_CORRIGEE")));
        jdbc.update("""
                insert into recruitment_notice_event (id, notice_id, action, to_status, actor_id, created_at)
                select gen_random_uuid(), id, 'ADD_DOCUMENT', 'BROUILLON', validated_by, now()
                from recruitment_notice where id = ?
                """, UUID.fromString(notice));
        notifications().andExpect(jsonPath("$.notifications[*].type", contains("DOSSIER_MODIFIE")));

        settings("{\"deadlineReminders\": true, \"noticeUpdates\": false, \"mutedTypes\": [], \"frequency\": \"IMMEDIATE\"}").andExpect(status().isNoContent());
        notifications().andExpect(jsonPath("$.notifications", hasSize(0)));
        jdbc.update("delete from recruitment_notice_event where notice_id = ?", UUID.fromString(notice));
    }

    @Test
    @DisplayName("Premium : ouverture, fin proche, puis fin")
    void tellsPremium() throws Exception {
        makePremium(email);
        notifications().andExpect(jsonPath("$.notifications[*].type", contains("PREMIUM_ACTIF")))
                .andExpect(jsonPath("$.notifications[0].premiumUntil").exists());
        endPremium("now() + interval '2 days'");
        notifications().andExpect(jsonPath("$.notifications[*].type", hasItem("PREMIUM_BIENTOT_FINI")));
        endPremium("now() - interval '1 day'");
        notifications().andExpect(jsonPath("$.notifications[*].type", hasItem("PREMIUM_FINI")))
                .andExpect(jsonPath("$.notifications[*].type", not(hasItem("PREMIUM_BIENTOT_FINI"))));
    }

    @Test
    void needsCandidate() throws Exception {
        assertUnauthenticated(mvc.perform(get(NOTIFICATIONS)));
        call(get(NOTIFICATIONS), bearerFor(Roles.SUPER_ADMIN)).andExpect(status().isForbidden());
    }

    private ResultActions notifications() throws Exception {
        return call(get(NOTIFICATIONS), bearer).andExpect(status().isOk());
    }

    private ResultActions settings(String body) throws Exception {
        return call(json(put(NOTIFICATIONS + "/settings"), body), bearer);
    }

    private void keep(String... notices) throws Exception {
        for (String id : notices) {
            call(put(FAVORITES + id), bearer).andExpect(status().isNoContent());
        }
    }

    private void search(String name, String keywords, boolean alert) throws Exception {
        call(json(post("/api/v1/candidate/saved-searches"), "{\"name\": \"%s\", \"alertEnabled\": %b, \"q\": \"%s\"}"
                .formatted(name, alert, keywords)), bearer).andExpect(status().isCreated());
    }

    private void endPremium(String end) {
        jdbc.update("update premium_subscription set starts_at = now() - interval '30 days', ends_at = " + end
                + " where user_id = (select id from app_user where email = ?)", email);
    }
}
