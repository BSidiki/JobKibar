package bf.jobkibar.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class SavedSearchIT extends IntegrationTest {

    private static final String SEARCHES = "/api/v1/candidate/saved-searches";

    private String bearer;

    @BeforeEach
    void signUp() throws Exception {
        bearer = candidateBearer();
    }

    @Test
    @DisplayName("Enregistrer une recherche avec tous ses critères, la relire, la renommer et la supprimer")
    void managesSearches() throws Exception {
        String organization = jdbc.queryForObject("insert into organization (name, acronym) values (?, 'OE') "
                + "returning id", UUID.class, "Organisme " + UUID.randomUUID()).toString();
        try {
            String id = read(create("""
                    {"name": " Infirmiers ", "alertEnabled": true, "q": " infirmier ", "country": ["ML", "BF", "ML"],
                     "category": ["SANTE_SOCIAL"], "type": ["CDD", "STAGE"], "sector": ["ONG"],
                     "organizationId": "%s",
                     "educationLevel": "Licence", "locality": " "}""".formatted(organization))
                    .andExpect(status().isCreated()), "$.id");
            call(get(SEARCHES), bearer).andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].id").value(id))
                    .andExpect(jsonPath("$.content[0].name").value("Infirmiers"))
                    .andExpect(jsonPath("$.content[0].alertEnabled").value(true))
                    .andExpect(jsonPath("$.content[0].q").value("infirmier"))
                    .andExpect(jsonPath("$.content[0].country", contains("ML", "BF")))
                    .andExpect(jsonPath("$.content[0].category", contains("SANTE_SOCIAL")))
                    .andExpect(jsonPath("$.content[0].type", contains("CDD", "STAGE")))
                    .andExpect(jsonPath("$.content[0].sector", contains("ONG")))
                    .andExpect(jsonPath("$.content[0].organization.acronym").value("OE"))
                    .andExpect(jsonPath("$.content[0].educationLevel").value("Licence"))
                    .andExpect(jsonPath("$.content[0].locality").isEmpty());

            call(json(put(SEARCHES + "/" + id), "{\"name\": \"Santé\", \"alertEnabled\": false}"), bearer)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Santé"))
                    .andExpect(jsonPath("$.alertEnabled").value(false))
                    .andExpect(jsonPath("$.q").value("infirmier"));

            for (int i = 0; i < 2; i++) {
                call(delete(SEARCHES + "/" + id), bearer).andExpect(status().isNoContent());
            }
            call(get(SEARCHES), bearer).andExpect(jsonPath("$.content", hasSize(0)));
            call(json(put(SEARCHES + "/" + id), "{\"name\": \"Santé\", \"alertEnabled\": false}"), bearer)
                    .andExpect(status().isNotFound());
        } finally {
            jdbc.update("delete from saved_search where organization_id = ?::uuid", organization);
            jdbc.update("delete from organization where id = ?::uuid", organization);
        }
    }

    @Test
    @DisplayName("Les nouveautés réunissent les avis des alertes actives, et se comptent jusqu'à leur ouverture")
    void tellsNews() throws Exception {
        String news = SEARCHES + "/news";
        call(get(news), bearer).andExpect(status().isOk()).andExpect(jsonPath("$.unseen").value(0));
        call(post(news + "/seen"), bearer).andExpect(status().isNoContent());
        try {
            insertNotice("Comptable paru avant", "PUBLIE", "null");
            create(search("Compta")).andExpect(status().isCreated());
            create("{\"name\": \"Burkina\", \"alertEnabled\": true, \"q\": \"comptable\", \"country\": [\"BF\"]}");
            create("{\"name\": \"Sans alerte\", \"alertEnabled\": false, \"q\": \"chauffeur\"}");
            String first = insertNotice("Comptable", "PUBLIE", "null");
            insertNotice("Chauffeur", "PUBLIE", "null");
            insertNotice("Comptable suspendu", "SUSPENDU", "null");
            call(get(news), bearer).andExpect(jsonPath("$.unseen").value(1))
                    .andExpect(jsonPath("$.notices[*].id", contains(first)));

            call(post(news + "/seen"), bearer).andExpect(status().isNoContent());
            call(get(news), bearer).andExpect(jsonPath("$.unseen").value(0))
                    .andExpect(jsonPath("$.notices[*].id", contains(first)));
            String second = insertNotice("Aide-comptable", "PUBLIE", "null");
            call(get(news), bearer).andExpect(jsonPath("$.unseen").value(1))
                    .andExpect(jsonPath("$.notices[*].id", contains(second, first)));
            call(get(news), candidateBearer()).andExpect(jsonPath("$.notices", hasSize(0)));
            assertUnauthenticated(mvc.perform(get(news)));
        } finally {
            deleteInsertedNotices();
        }
    }

    @Test
    void validatesRequests() throws Exception {
        assertRefused("\"locality\": \" \"", "NoCriteria");
        assertRefused("\"country\": [\"FR\"]", "UnknownReference");
        assertRefused("\"category\": [\"INCONNUE\"]", "UnknownReference");
        assertRefused("\"organizationId\": \"" + UUID.randomUUID() + "\"", "UnknownReference");
        assertRefused("\"q\": \"a\", \"language\": \"de\"", "Pattern");
        create("{\"name\": \" \", \"alertEnabled\": true, \"q\": \"a\"}").andExpect(status().isBadRequest());
        create("{\"name\": \"A\", \"q\": \"a\"}").andExpect(status().isBadRequest());
        create("{\"name\": \"A\", \"alertEnabled\": true, \"type\": [\"AUTRE\"]}").andExpect(status().isBadRequest());
        create("{\"name\": \"A\", \"alertEnabled\": true, \"type\": [null]}").andExpect(status().isBadRequest());
        call(get(SEARCHES).param("sort", "userId"), bearer).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Dix recherches au plus, trente avec Premium")
    void capsSearches() throws Exception {
        for (int i = 0; i < 10; i++) {
            create(search("Recherche " + i)).andExpect(status().isCreated());
        }
        create(search("De trop")).andExpect(status().isConflict());
        makePremium(jdbc.queryForObject("select email from app_user where id = (select user_id from saved_search "
                + "order by created_at desc limit 1)", String.class));
        for (int i = 10; i < 30; i++) {
            create(search("Recherche " + i)).andExpect(status().isCreated());
        }
        create(search("De trop")).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Chacun ne voit et ne modifie que ses recherches, et il faut un compte candidat")
    void isPrivate() throws Exception {
        String id = read(create(search("Privée")), "$.id");
        String other = candidateBearer();
        call(get(SEARCHES), other).andExpect(jsonPath("$.content", hasSize(0)));
        call(json(put(SEARCHES + "/" + id), "{\"name\": \"Prise\", \"alertEnabled\": false}"), other)
                .andExpect(status().isNotFound());
        call(delete(SEARCHES + "/" + id), other).andExpect(status().isNoContent());
        call(get(SEARCHES), bearer).andExpect(jsonPath("$.content[0].name").value("Privée"));

        assertUnauthenticated(mvc.perform(get(SEARCHES)));
        assertUnauthenticated(mvc.perform(json(post(SEARCHES), search("Anonyme"))));
        call(get(SEARCHES), bearerFor(Roles.SUPER_ADMIN)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Supprimer son compte efface ses recherches")
    void disappearsWithAccount() throws Exception {
        String id = read(create(search("À effacer")), "$.id");
        call(json(post("/api/v1/candidate/account/deletion"), "{\"password\": \"" + ADMIN_PASSWORD + "\"}"), bearer)
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from saved_search where id = ?::uuid", Integer.class, id))
                .isZero();
    }

    @Test
    @DisplayName("Ouvrir le lien d'arrêt ne coupe rien ; le confirmer coupe toutes les alertes")
    void unsubscribes() throws Exception {
        String id = read(create(search("Première")), "$.id");
        create(search("Seconde"));
        String otherBearer = candidateBearer();
        call(json(post(SEARCHES), search("Autre candidat")), otherBearer).andExpect(status().isCreated());
        String link = "/api/v1/public/alerts/unsubscribe?lang=fr&key=" + jdbc.queryForObject(
                "select unsubscribe_key from alert_recipient where user_id = "
                        + "(select user_id from saved_search where id = ?::uuid)", String.class, id);

        mvc.perform(get(link)).andExpect(status().isOk())
                .andExpect(content().contentType("text/html;charset=UTF-8"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Arrêter toutes les alertes")));
        call(get(SEARCHES), bearer).andExpect(jsonPath("$.content[*].alertEnabled", contains(true, true)));

        mvc.perform(post(link).param("List-Unsubscribe", "One-Click")).andExpect(status().isOk());
        call(get(SEARCHES), bearer).andExpect(jsonPath("$.content[*].alertEnabled", contains(false, false)));
        call(get(SEARCHES), otherBearer).andExpect(jsonPath("$.content[0].alertEnabled").value(true));

        mvc.perform(post("/api/v1/public/alerts/unsubscribe?key=" + UUID.randomUUID())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/public/alerts/unsubscribe?key=abc")).andExpect(status().isBadRequest());
    }

    private void assertRefused(String criteria, String code) throws Exception {
        create("{\"name\": \"A\", \"alertEnabled\": true, " + criteria + "}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value(code));
    }

    private static String search(String name) {
        return "{\"name\": \"" + name + "\", \"alertEnabled\": true, \"q\": \"comptable\"}";
    }

    private ResultActions create(String body) throws Exception {
        return call(json(post(SEARCHES), body), bearer);
    }
}
