package bf.jobkibar.recruitment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.recruitment.application.NoticeAdministrationService;
import bf.jobkibar.support.IntegrationTest;
import tools.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin : les requêtes MockMvc partagent sa transaction. */
@Transactional
class RecruitmentNoticeIT extends IntegrationTest {

    private static final String ADMIN = "/api/v1/admin/notices";
    private static final String PUBLIC = "/api/v1/public/notices";
    private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);

    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private NoticeAdministrationService service;

    private String bearer;
    private String organizationId;
    private String sourceId;

    @BeforeEach
    void prepare() throws Exception {
        bearer = bearerFor(Roles.ADMIN_RECRUITMENT);
        organizationId = read(send(post("/api/v1/admin/organizations"), Map.of(
                "name", "Office de Santé", "acronym", "OSB", "active", true)), "$.id");
        sourceId = read(send(post("/api/v1/admin/sources"), Map.of(
                "name", "Site officiel", "url", "https://exemple.test", "collectionAuthorized", false,
                "active", true)), "$.id");
    }

    @Test
    @DisplayName("Parcours complet : brouillon, vérification, validation, publication, historique")
    void followsWholeWorkflow() throws Exception {
        String id = read(create(Map.of("title", "Infirmier")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("BROUILLON"))
                .andExpect(jsonPath("$.type").isEmpty())
                .andExpect(jsonPath("$.missingFields", hasSize(8))), "$.id");

        apply(id, "SUBMIT").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("description", "language",
                        "organizationId", "countryId", "categoryId", "sourceId", "sourceUrl", "publicationDate")));
        assertConflict(apply(id, "PUBLISH"));
        assertConflict(apply(id, "VALIDATE"));

        update(id, complete("Infirmier")).andExpect(status().isOk())
                .andExpect(jsonPath("$.missingFields", hasSize(0)));
        apply(id, "SUBMIT").andExpect(jsonPath("$.status").value("A_VERIFIER"));
        assertConflict(apply(id, "PUBLISH"));
        assertNotPublic(id);

        apply(id, "VALIDATE").andExpect(jsonPath("$.status").value("VALIDE"))
                .andExpect(jsonPath("$.validatedByName").value("Compte de test"))
                .andExpect(jsonPath("$.validatedAt").isNotEmpty())
                .andExpect(jsonPath("$.allowedActions", containsInAnyOrder("PUBLISH", "RETURN_TO_DRAFT")));
        assertNotPublic(id);

        apply(id, "PUBLISH").andExpect(jsonPath("$.status").value("PUBLIE"));
        mvc.perform(get(PUBLIC + "/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceName").value("Site officiel"))
                .andExpect(jsonPath("$.sourceUrl").value("https://exemple.test/avis/1"))
                .andExpect(jsonPath("$.language").value("FR"))
                .andExpect(jsonPath("$.positionCount").isEmpty())
                .andExpect(jsonPath("$.validatedBy").doesNotExist())
                .andExpect(jsonPath("$.status").doesNotExist());

        call(get(ADMIN + "/" + id + "/history")).andExpect(jsonPath("$.content[*].action",
                        contains("CREATE", "UPDATE", "SUBMIT", "VALIDATE", "PUBLISH")))
                .andExpect(jsonPath("$.content[4].fromStatus").value("VALIDE"))
                .andExpect(jsonPath("$.content[4].actorName").value("Compte de test"));
    }

    @Test
    @DisplayName("Un avis publié ne se corrige qu'après suspension et exige une nouvelle validation")
    void correctionRequiresNewValidation() throws Exception {
        String id = published(complete("Infirmier"));
        assertConflict(update(id, complete("Modifié")));

        apply(id, "SUSPEND").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("comment"));
        apply(id, "SUSPEND", "Erreur signalée").andExpect(jsonPath("$.status").value("SUSPENDU"));
        assertNotPublic(id);
        apply(id, "RESUME").andExpect(jsonPath("$.status").value("PUBLIE"));
        apply(id, "SUSPEND", "Titre faux");
        apply(id, "RETURN_TO_DRAFT").andExpect(jsonPath("$.validatedBy").isEmpty())
                .andExpect(jsonPath("$.publishedAt").isEmpty());
        update(id, complete("Corrigé")).andExpect(status().isOk());
        assertConflict(apply(id, "PUBLISH"));

        apply(id, "SUBMIT");
        apply(id, "REJECT", "Source introuvable").andExpect(jsonPath("$.status").value("REJETE"));
        assertNotPublic(id);
        call(get(ADMIN + "/" + id + "/history").param("sort", "createdAt,desc"))
                .andExpect(jsonPath("$.content[0].comment").value("Source introuvable"));
        apply(id, "ARCHIVE").andExpect(jsonPath("$.allowedActions", hasSize(0)));
        assertNotPublic(id);
    }

    @Test
    @DisplayName("On ne valide ni n'écrase une version que l'on n'a pas relue")
    void rejectsStaleVersion() throws Exception {
        String id = read(create(complete("Infirmier")), "$.id");
        apply(id, "SUBMIT");
        int reviewed = version(id);
        update(id, complete("Changé pendant la relecture")).andExpect(status().isOk());

        assertConflict(send(post(ADMIN + "/" + id + "/transitions"),
                Map.of("action", "VALIDATE", "version", reviewed)));
        Map<String, Object> stale = complete("Écrasement");
        stale.put("version", reviewed);
        assertConflict(send(put(ADMIN + "/" + id), stale));
        send(put(ADMIN + "/" + id), complete("Sans version")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("version"));

        Map<String, Object> incomplete = complete("Incomplet");
        incomplete.remove("sourceUrl");
        update(id, incomplete).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", contains("sourceUrl")));
    }

    @Test
    @DisplayName("Un avis disparaît dès la date limite dépassée, puis passe au statut EXPIRE")
    void expiresAfterDeadline() throws Exception {
        Map<String, Object> notice = complete("Infirmier");
        notice.put("publicationDate", TODAY.minusDays(10).toString());
        notice.put("deadline", TODAY.toString());
        String id = published(notice);
        String open = published(complete("Sans date limite"));
        flush();
        assertThat(service.expireOverdue()).isZero();
        mvc.perform(get(PUBLIC + "/" + id)).andExpect(status().isOk());
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.content[*].id", hasItem(id)));

        flush();
        jdbc.update("update recruitment_notice set deadline = ? where id = ?", TODAY.minusDays(1), UUID.fromString(id));
        assertNotPublic(id);

        assertThat(service.expireOverdue()).isEqualTo(1);
        flush();
        call(get(ADMIN + "/" + id)).andExpect(jsonPath("$.status").value("EXPIRE"));
        call(get(ADMIN + "/" + id + "/history").param("sort", "createdAt,desc"))
                .andExpect(jsonPath("$.content[0].action").value("EXPIRE"))
                .andExpect(jsonPath("$.content[0].actorId").isEmpty());
        mvc.perform(get(PUBLIC + "/" + open)).andExpect(status().isOk());
    }

    @Test
    void refusesToPublishAfterDeadline() throws Exception {
        Map<String, Object> notice = complete("Trop tard");
        notice.put("publicationDate", TODAY.minusDays(10).toString());
        notice.put("deadline", TODAY.minusDays(1).toString());
        String id = read(create(notice), "$.id");
        apply(id, "SUBMIT");
        apply(id, "VALIDATE");
        assertConflict(apply(id, "PUBLISH"));
    }

    @Test
    @DisplayName("Recherche par mots-clés sans accents ni casse, et filtres combinables")
    void searchesAndFilters() throws Exception {
        Map<String, Object> first = complete("Ingénieur réseau");
        first.put("categoryId", reference("category", "INFORMATIQUE_TELECOMS"));
        first.put("type", "STAGE");
        first.put("locality", "Bobo-Dioulasso");
        first.put("educationLevel", "Licence");
        first.put("publicationDate", "2026-01-10");
        first.put("deadline", TODAY.plusDays(5).toString());
        String network = published(first);
        Map<String, Object> second = complete("Comptable 100%");
        second.put("countryId", reference("country", "ML"));
        second.put("publicationDate", "2026-03-10");
        String accountant = published(second);
        create(complete("Ingénieur en brouillon"));

        assertFound("", network, accountant);
        assertFound("q=INGENIEUR", network);
        assertFound("q=reseau osb", network);
        assertFound("q=sante", network, accountant);
        assertFound("q=réseau comptable");
        assertFound("q=100%", accountant);
        assertFound("q=%", accountant);
        assertFound("country=BF", network);
        assertFound("country=BF&country=ML&country=NE", network, accountant);
        assertFound("country=NE");
        assertFound("category=INFORMATIQUE_TELECOMS", network);
        assertFound("type=STAGE", network);
        assertFound("type=CDI");
        assertFound("locality=bobo", network);
        assertFound("educationLevel=LICENCE", network);
        assertFound("organizationId=" + organizationId, network, accountant);
        assertFound("organizationId=" + UUID.randomUUID());
        assertFound("publishedFrom=2026-03-10", accountant);
        assertFound("publishedTo=2026-01-10", network);
        assertFound("deadlineTo=" + TODAY.plusDays(5), network);
        assertFound("country=BF&type=STAGE&q=dioulasso", network);

        mvc.perform(get(PUBLIC).param("sort", "title").param("size", "1"))
                .andExpect(jsonPath("$.content[0].id").value(accountant))
                .andExpect(jsonPath("$.content[0].description").doesNotExist())
                .andExpect(jsonPath("$.content[0].country.code").value("ML"))
                .andExpect(jsonPath("$.totalPages").value(2));
        call(get(ADMIN).param("status", "BROUILLON", "A_VERIFIER"))
                .andExpect(jsonPath("$.content[*].title", contains("Ingénieur en brouillon")));
        call(get(ADMIN).param("q", "ingenieur")).andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("Un niveau est reconnu sous ses écritures courantes, sans confondre Bac et Bac+3")
    void recognizesEducationLevels() throws Exception {
        Map<String, String> ids = new HashMap<>();
        for (String level : new String[] {"Baccalauréat", "BAC + 3 minimum", "Licence en droit", "BEPC ou CAP",
                "Bac+5, Master", "BTS"}) {
            Map<String, Object> notice = complete("Poste " + level);
            notice.put("educationLevel", level);
            ids.put(level, published(notice));
        }
        assertFound("educationLevel=BAC", ids.get("Baccalauréat"));
        assertFound("educationLevel=BAC2", ids.get("BTS"));
        assertFound("educationLevel=LICENCE", ids.get("BAC + 3 minimum"), ids.get("Licence en droit"));
        assertFound("educationLevel=MASTER", ids.get("Bac+5, Master"));
        assertFound("educationLevel=BEPC", ids.get("BEPC ou CAP"));
        assertFound("educationLevel=CAP_BEP", ids.get("BEPC ou CAP"));
        assertFound("educationLevel=DOCTORAT");
        assertFound("educationLevel=en droit", ids.get("Licence en droit"));
    }

    @Test
    @DisplayName("Formation publiée et retrouvée par son type")
    void publishesTraining() throws Exception {
        Map<String, Object> training = complete("Formation en irrigation");
        training.put("type", "FORMATION");
        String id = published(training);
        assertFound("type=FORMATION", id);
        assertFound("type=BOURSE");
    }

    @Test
    @DisplayName("Bourses, secteur de l'organisme, et tri par pertinence")
    void filtersBySectorAndRanks() throws Exception {
        Map<String, Object> grant = complete("Études en agronomie");
        grant.put("type", "BOURSE");
        grant.put("description", "Bourse ouverte aux comptables.");
        String scholarship = published(grant);
        String accountant = published(complete("Comptable"));
        assertFound("type=BOURSE", scholarship);

        assertFound("sector=ADMINISTRATION");
        jdbc.update("update organization set sector = 'ADMINISTRATION' where id = ?::uuid", organizationId.toString());
        assertFound("sector=ADMINISTRATION&sector=ONG", scholarship, accountant);
        assertFound("sector=ONG");

        // Sans tri par pertinence, le plus ancien mis en ligne resterait dernier.
        jdbc.update("update recruitment_notice set published_at = published_at - interval '1 day' where id = ?::uuid",
                accountant);
        mvc.perform(get(PUBLIC).param("q", "comptable"))
                .andExpect(jsonPath("$.content[*].id", contains(scholarship, accountant)));
        mvc.perform(get(PUBLIC).param("q", "comptable").param("sort", "relevance").param("size", "1"))
                .andExpect(jsonPath("$.content[*].id", contains(accountant)))
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get(PUBLIC).param("sort", "relevance"))
                .andExpect(jsonPath("$.content[*].id", contains(scholarship, accountant)));
    }

    @Test
    void rejectsInvalidSearch() throws Exception {
        for (String query : new String[] {"sort=validatedBy", "sort=searchText", "publishedFrom=hier",
                "type=INCONNU", "sector=INCONNU", "organizationId=x", "q=" + "a".repeat(101)}) {
            String[] parts = query.split("=");
            mvc.perform(get(PUBLIC).param(parts[0], parts[1])).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.errors[0].field").value(parts[0]))
                    .andExpect(content().string(not(containsString("java."))));
        }
        mvc.perform(get("/api/v1/public/organizations").param("sort", "country.id"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void validatesContent() throws Exception {
        Map<String, Object> notice = complete(" ");
        notice.put("sourceUrl", "javascript:alert(1)");
        notice.put("positionCount", 0);
        create(notice).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("title", "sourceUrl", "positionCount")));

        notice = complete("Dates");
        notice.put("deadline", TODAY.minusDays(1).toString());
        create(notice).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("deadline"));

        notice = complete("Référence");
        notice.put("categoryId", UUID.randomUUID().toString());
        create(notice).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("categoryId"));
        assertThat(mvc.perform(get(PUBLIC + "/" + UUID.randomUUID())).andReturn().getResponse().getStatus())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("Un organisme désactivé reste sur les avis existants mais ne peut plus être choisi")
    void keepsDeactivatedReference() throws Exception {
        String id = read(create(complete("Existant")), "$.id");
        mvc.perform(get("/api/v1/public/organizations").param("q", "osb"))
                .andExpect(jsonPath("$.content[*].id", contains(organizationId)));
        send(put("/api/v1/admin/organizations/" + organizationId),
                Map.of("name", "Office de Santé", "acronym", "OSB", "active", false)).andExpect(status().isOk());

        update(id, complete("Toujours modifiable")).andExpect(status().isOk());
        create(complete("Nouveau")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("organizationId"));
        mvc.perform(get("/api/v1/public/organizations").param("q", "osb"))
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    @DisplayName("Un avis publié reste en ligne avec le nom corrigé de son organisme et de sa source désactivés")
    void keepsPublishedNoticeOnline() throws Exception {
        String id = published(complete("En ligne"));
        send(put("/api/v1/admin/organizations/" + organizationId),
                Map.of("name", "Office national de Santé", "active", false)).andExpect(status().isOk());
        send(put("/api/v1/admin/sources/" + sourceId), Map.of("name", "Journal officiel", "url",
                "https://exemple.test", "collectionAuthorized", false, "active", false)).andExpect(status().isOk());
        flush();

        assertFound("q=national", id);
        mvc.perform(get(PUBLIC + "/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.organization.name").value("Office national de Santé"))
                .andExpect(jsonPath("$.sourceName").value("Journal officiel"));
    }

    @Test
    void onlyRecruitmentAdminsManageNotices() throws Exception {
        String id = read(create(complete("Protégé")), "$.id");
        String[] paths = {ADMIN, ADMIN + "/" + id, ADMIN + "/" + id + "/history"};
        String commercial = bearerFor(Roles.ADMIN_COMMERCIAL);
        for (String path : paths) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).header("Authorization", commercial)).andExpect(status().isForbidden());
        }
        String action = "{\"action\": \"SUBMIT\", \"version\": 0}";
        mvc.perform(json(post(ADMIN + "/" + id + "/transitions"), action)).andExpect(status().isUnauthorized());
        mvc.perform(json(post(ADMIN + "/" + id + "/transitions"), action).header("Authorization", commercial))
                .andExpect(status().isForbidden());
        mvc.perform(json(post(ADMIN), "{\"title\": \"x\"}").header("Authorization", commercial))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("La base refuse elle-même la publication d'un avis complet mais non validé")
    void databaseRefusesUnvalidatedPublication() throws Exception {
        String id = read(create(complete("Contournement")), "$.id");
        flush();
        assertThatThrownBy(() -> jdbc.update(
                "update recruitment_notice set status = 'PUBLIE', published_at = now() where id = ?",
                UUID.fromString(id)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_notice_validated");
    }

    private Map<String, Object> complete(String title) {
        return new HashMap<>(Map.of(
                "title", title, "description", "Description officielle", "language", "FR",
                "organizationId", organizationId, "countryId", reference("country", "BF"),
                "categoryId", reference("category", "SANTE_SOCIAL"), "sourceId", sourceId,
                "sourceUrl", "https://exemple.test/avis/1", "publicationDate", TODAY.toString()));
    }

    private String reference(String table, String code) {
        return jdbc.queryForObject("select id from " + table + " where code = ?", UUID.class, code).toString();
    }

    private String published(Map<String, Object> notice) throws Exception {
        String id = read(create(notice).andExpect(status().isCreated()), "$.id");
        apply(id, "SUBMIT").andExpect(status().isOk());
        apply(id, "VALIDATE").andExpect(status().isOk());
        apply(id, "PUBLISH").andExpect(status().isOk());
        return id;
    }

    private ResultActions create(Map<String, Object> notice) throws Exception {
        return send(post(ADMIN), notice);
    }

    private ResultActions update(String id, Map<String, Object> notice) throws Exception {
        notice.put("version", version(id));
        return send(put(ADMIN + "/" + id), notice);
    }

    private ResultActions apply(String id, String action) throws Exception {
        return apply(id, action, "");
    }

    private ResultActions apply(String id, String action, String comment) throws Exception {
        return send(post(ADMIN + "/" + id + "/transitions"),
                Map.of("action", action, "version", version(id), "comment", comment));
    }

    private int version(String id) throws Exception {
        return JsonPath.read(call(get(ADMIN + "/" + id)).andReturn().getResponse().getContentAsString(), "$.version");
    }

    private void assertFound(String query, String... ids) throws Exception {
        MockHttpServletRequestBuilder request = get(PUBLIC);
        for (String parameter : query.isEmpty() ? new String[0] : query.split("&")) {
            String[] parts = parameter.split("=", 2);
            request.param(parts[0], parts[1]);
        }
        mvc.perform(request).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(ids)))
                .andExpect(jsonPath("$.totalElements").value(ids.length));
    }

    private void assertNotPublic(String id) throws Exception {
        flush();
        mvc.perform(get(PUBLIC + "/" + id)).andExpect(status().isNotFound());
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.content[*].id", not(hasItem(id))));
    }

    private static void assertConflict(ResultActions result) throws Exception {
        result.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    private ResultActions call(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", bearer));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Map<String, Object> body) throws Exception {
        return call(json(request, mapper.writeValueAsString(body)));
    }

    /** Simule des requêtes indépendantes : la prochaine lecture vient de la base. */
    private void flush() {
        entityManager.flush();
        entityManager.clear();
    }
}
