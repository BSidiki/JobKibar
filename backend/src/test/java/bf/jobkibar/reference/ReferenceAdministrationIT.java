package bf.jobkibar.reference;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin : les requêtes MockMvc partagent sa transaction. */
@Transactional
class ReferenceAdministrationIT extends IntegrationTest {

    private static final String ORGANIZATIONS = "/api/v1/admin/organizations";
    private static final String CATEGORIES = "/api/v1/admin/categories";
    private static final String SOURCES = "/api/v1/admin/sources";

    private String bearer;
    private UUID burkina;

    @BeforeEach
    void logIn() throws Exception {
        bearer = bearerFor(Roles.SUPER_ADMIN);
        burkina = jdbc.queryForObject("select id from country where code = 'BF'", UUID.class);
    }

    @Test
    @DisplayName("Une catégorie désactivée disparaît de la liste publique, pas de l'administration")
    void managesCategories() throws Exception {
        String id = read(send(post(CATEGORIES), category("SANTE", "Santé", true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").isNotEmpty()), "$.id");
        mvc.perform(get("/api/v1/public/categories")).andExpect(jsonPath("$.content[*].code", hasItem("SANTE")));

        send(put(CATEGORIES + "/" + id), category("SANTE", "Santé publique", false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nameFr").value("Santé publique"));
        mvc.perform(get("/api/v1/public/categories")).andExpect(jsonPath("$.content[*].code", not(hasItem("SANTE"))));
        call(get(CATEGORIES + "/" + id)).andExpect(jsonPath("$.active").value(false));

        assertConflict(send(post(CATEGORIES), category("SANTE", "Doublon", true)));
    }

    @Test
    void managesCountries() throws Exception {
        send(put("/api/v1/admin/countries/" + burkina),
                "{\"nameFr\": \"Burkina\", \"nameEn\": \"Burkina\", \"active\": true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("BF"))
                .andExpect(jsonPath("$.nameFr").value("Burkina"));
        assertConflict(send(post("/api/v1/admin/countries"),
                "{\"code\": \"ML\", \"nameFr\": \"Mali\", \"nameEn\": \"Mali\", \"active\": true}"));
    }

    @Test
    void managesAndSearchesOrganizations() throws Exception {
        String id = read(send(post(ORGANIZATIONS), organization("Office_National de l'Eau", "ONEA", burkina))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.countryCode").value("BF")), "$.id");
        send(post(ORGANIZATIONS), organization("Organisme régional", "OR", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.countryId").isEmpty());

        call(get(ORGANIZATIONS).param("q", "national DE")).andExpect(jsonPath("$.content[*].id", contains(id)));
        call(get(ORGANIZATIONS).param("q", "onea")).andExpect(jsonPath("$.content[*].id", contains(id)));
        call(get(ORGANIZATIONS).param("q", "e_n")).andExpect(jsonPath("$.content[*].id", contains(id)));
        call(get(ORGANIZATIONS).param("q", "%")).andExpect(jsonPath("$.content", hasSize(0)));
        call(get(ORGANIZATIONS).param("countryId", burkina.toString()).param("active", "true"))
                .andExpect(jsonPath("$.content[*].id", contains(id)));
        call(get(ORGANIZATIONS).param("active", "false")).andExpect(jsonPath("$.totalElements").value(0));

        send(put(ORGANIZATIONS + "/" + id), organization("Office_National de l'Eau", "O.N.E.A.", burkina))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acronym").value("O.N.E.A."));
    }

    @Test
    @DisplayName("La recherche ignore les accents, dans la demande comme dans les noms")
    void searchesWithoutAccents() throws Exception {
        String id = read(send(post(ORGANIZATIONS), organization("Ministère de la Santé", null, burkina)), "$.id");
        send(post(ORGANIZATIONS), organization("Ministère du Plan", null, burkina)).andExpect(status().isCreated());
        String source = read(send(post(SOURCES), source("https://exemple.test/sante", burkina, id)
                .replace("Site officiel", "Portail Santé")), "$.id");
        for (String text : List.of("sante", "SANTÉ", "ministere de la sànte")) {
            call(get(ORGANIZATIONS).param("q", text)).andExpect(jsonPath("$.content[*].id", contains(id)));
        }
        call(get(SOURCES).param("q", "sante")).andExpect(jsonPath("$.content[*].id", contains(source)));
    }

    @Test
    @DisplayName("Un organisme est unique par pays, sans tenir compte de la casse")
    void rejectsDuplicateOrganizations() throws Exception {
        send(post(ORGANIZATIONS), organization("Ministère", null, burkina)).andExpect(status().isCreated());
        send(post(ORGANIZATIONS), organization("Ministère", null, null)).andExpect(status().isCreated());
        assertConflict(send(post(ORGANIZATIONS), organization("MINISTÈRE", null, burkina)));
        assertConflict(send(post(ORGANIZATIONS), organization("ministère", null, null)));
    }

    @Test
    void managesSources() throws Exception {
        String organizationId = read(send(post(ORGANIZATIONS), organization("Éditeur", null, burkina)), "$.id");
        String id = read(send(post(SOURCES), source("https://exemple.test/avis", burkina, organizationId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.collectionAuthorized").value(false))
                .andExpect(jsonPath("$.organizationName").value("Éditeur")), "$.id");

        call(get(SOURCES).param("organizationId", organizationId).param("q", "officiel"))
                .andExpect(jsonPath("$.content[*].id", contains(id)));
        send(put(SOURCES + "/" + id), source("https://exemple.test/avis", null, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").isEmpty());
        assertConflict(send(post(SOURCES), source("https://exemple.test/avis", null, null)));
    }

    @Test
    @DisplayName("Un organisme se désactive et se réactive, et ne peut pas prendre le nom d'un autre")
    void updatesOrganizations() throws Exception {
        send(post(ORGANIZATIONS), organization("Ministère", null, burkina)).andExpect(status().isCreated());
        String created = organization("Office", "OF", burkina);
        String id = read(send(post(ORGANIZATIONS), created), "$.id");

        assertConflict(send(put(ORGANIZATIONS + "/" + id), organization("ministère", null, burkina)));
        send(put(ORGANIZATIONS + "/" + id), inactive(created)).andExpect(jsonPath("$.active").value(false));
        call(get(ORGANIZATIONS).param("active", "false")).andExpect(jsonPath("$.content[*].id", contains(id)));
        call(get(ORGANIZATIONS).param("active", "true")).andExpect(jsonPath("$.content[*].id", not(hasItem(id))));
        send(put(ORGANIZATIONS + "/" + id), created).andExpect(jsonPath("$.active").value(true));
        send(put(ORGANIZATIONS + "/" + id), created.replace("\"active\"", "\"sector\": \"ONG\", \"active\""))
                .andExpect(jsonPath("$.sector").value("ONG"));
        send(put(ORGANIZATIONS + "/" + id), created.replace("\"active\"", "\"sector\": \"AUTRE\", \"active\""))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Une source se désactive et se réactive, et ne peut pas prendre l'adresse d'une autre")
    void updatesSources() throws Exception {
        send(post(SOURCES), source("https://exemple.test/a", null, null)).andExpect(status().isCreated());
        String created = source("https://exemple.test/b", burkina, null);
        String id = read(send(post(SOURCES), created), "$.id");

        assertConflict(send(put(SOURCES + "/" + id), source("https://exemple.test/a", burkina, null)));
        send(put(SOURCES + "/" + id), inactive(created)).andExpect(jsonPath("$.active").value(false));
        call(get(SOURCES).param("active", "false")).andExpect(jsonPath("$.content[*].id", contains(id)));
        send(put(SOURCES + "/" + id), created).andExpect(jsonPath("$.active").value(true));
    }

    @Test
    @DisplayName("Les champs invalides sont tous signalés, avec un message en français")
    void reportsEveryInvalidField() throws Exception {
        send(post(SOURCES), "{\"name\": \" \", \"url\": \"javascript:alert(1)\", \"active\": true}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value("Les données envoyées sont invalides."))
                .andExpect(jsonPath("$.errors[*].field",
                        containsInAnyOrder("name", "url", "collectionAuthorized")))
                .andExpect(jsonPath("$.errors[?(@.field == 'name')].code", contains("NotBlank")))
                .andExpect(jsonPath("$.errors[?(@.field == 'name')].message", contains("ne doit pas être vide")));

        send(post(ORGANIZATIONS), organization("Organisme", null, UUID.randomUUID()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("countryId"));
        send(post(CATEGORIES), category("code invalide", "x", true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("code"));
        assertError(call(get(CATEGORIES).param("sort", "motDePasse")), 400, "VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Les erreurs techniques gardent le format commun, sans détail interne")
    void reportsProtocolErrors() throws Exception {
        assertError(call(get(CATEGORIES + "/" + UUID.randomUUID())), 404, "NOT_FOUND");
        assertError(call(get(CATEGORIES + "/pas-un-uuid")), 400, "MALFORMED_REQUEST");
        assertError(call(get("/api/v1/admin/inexistant")), 404, "NOT_FOUND");
        assertError(call(delete(CATEGORIES)), 405, "METHOD_NOT_ALLOWED");
        assertError(send(post(CATEGORIES), "{\"code\": "), 400, "MALFORMED_REQUEST");
        assertError(call(post(CATEGORIES).contentType(MediaType.TEXT_PLAIN).content("x")),
                415, "UNSUPPORTED_MEDIA_TYPE");
    }

    private ResultActions call(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", bearer));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return call(json(request, body));
    }

    private static void assertConflict(ResultActions result) throws Exception {
        assertError(result, 409, "CONFLICT");
    }

    private static void assertError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.instance").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(content().string(not(containsString("Exception"))));
    }

    private static String category(String code, String nameFr, boolean active) {
        return "{\"code\": \"%s\", \"nameFr\": \"%s\", \"nameEn\": \"Name\", \"active\": %s}"
                .formatted(code, nameFr, active);
    }

    private static String organization(String name, String acronym, UUID countryId) {
        return "{\"name\": \"%s\", \"acronym\": %s, \"countryId\": %s, \"active\": true}"
                .formatted(name, quote(acronym), quote(countryId));
    }

    private static String source(String url, UUID countryId, String organizationId) {
        return ("{\"name\": \"Site officiel\", \"url\": \"%s\", \"countryId\": %s, \"organizationId\": %s,"
                + " \"collectionAuthorized\": false, \"active\": true}")
                .formatted(url, quote(countryId), quote(organizationId));
    }

    private static String inactive(String body) {
        return body.replace("\"active\": true", "\"active\": false");
    }

    private static String quote(Object value) {
        return value == null ? "null" : "\"" + value + "\"";
    }
}
