package bf.jobkibar.identity;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin : les requêtes MockMvc partagent sa transaction. */
@Transactional
class CandidateAdministrationIT extends IntegrationTest {

    private static final String CANDIDATES = "/api/v1/admin/candidates";
    private static final String REASON = "{\"reason\": \"Faux profil\"}";

    @Autowired
    private EntityManager entityManager;

    private String bearer;
    private String email;
    private String candidate;
    private String id;
    private String refreshToken;

    @BeforeEach
    void prepare() throws Exception {
        bearer = bearerFor(Roles.SUPER_ADMIN);
        email = UUID.randomUUID() + "@test.jobkibar";
        ResultActions session = register(email, ADMIN_PASSWORD).andExpect(status().isCreated());
        candidate = "Bearer " + read(session, "$.accessToken");
        id = read(session, "$.user.id");
        refreshToken = read(session, "$.refreshToken");
        entityManager.flush();
        jdbc.update("update app_user set full_name = 'Aïcha Ouédraogo', phone = '+22670123456' where id = ?",
                UUID.fromString(id));
        entityManager.clear();
    }

    @Test
    @DisplayName("La liste se cherche par nom, e-mail ou téléphone, et ne montre aucun administrateur")
    void searchesCandidates() throws Exception {
        for (String text : new String[] {"aicha oued", email, "70 12 34"}) {
            call(get(CANDIDATES).param("q", text), bearer).andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", contains(id)))
                    .andExpect(jsonPath("$.content[0].country").value("BF"))
                    .andExpect(jsonPath("$.content[0].state").value("NON_VERIFIE"))
                    .andExpect(content().string(not(containsString("assword"))));
        }
        call(get(CANDIDATES).param("q", "aicha").param("country", "ML"), bearer)
                .andExpect(jsonPath("$.content", hasSize(0)));
        call(get(CANDIDATES).param("q", "Compte de test"), bearer).andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    @DisplayName("Une suspension coupe l'accès aussitôt ; la réactivation le rend, avec le même mot de passe")
    void suspendsAndReactivates() throws Exception {
        call(get("/api/v1/candidate/premium"), candidate).andExpect(status().isOk());
        call(json(post(CANDIDATES + "/" + id + "/suspend"), "{\"reason\": \" \"}"), bearer)
                .andExpect(status().isBadRequest());
        call(json(post(CANDIDATES + "/" + id + "/suspend"), REASON), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SUSPENDU"));

        assertUnauthenticated(call(get("/api/v1/candidate/premium"), candidate));
        refresh(refreshToken).andExpect(status().isUnauthorized());
        loginCandidate().andExpect(status().isUnauthorized());
        call(get(CANDIDATES).param("state", "SUSPENDU").param("q", email), bearer)
                .andExpect(jsonPath("$.content", hasSize(1)));
        call(get(CANDIDATES).param("state", "NON_VERIFIE").param("q", email), bearer)
                .andExpect(jsonPath("$.content", hasSize(0)));

        call(post(CANDIDATES + "/" + id + "/reactivate"), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("NON_VERIFIE"));
        loginCandidate().andExpect(status().isOk());

        call(get("/api/v1/admin/audit-log?type=CANDIDATE"), bearer)
                .andExpect(jsonPath("$.content[*].action", contains("REACTIVATE", "DEACTIVATE")))
                .andExpect(jsonPath("$.content[1].detail").value("Motif : Faux profil"))
                .andExpect(content().string(not(containsString(email))));
    }

    @Test
    @DisplayName("Les comptes par état s'additionnent, et un administrateur n'est pas un candidat")
    void countsStates() throws Exception {
        ResultActions counts = call(get(CANDIDATES + "/counts"), bearer).andExpect(status().isOk());
        String body = counts.andReturn().getResponse().getContentAsString();
        var values = JsonPath.parse(body);
        int sum = values.<Integer>read("$.active") + values.<Integer>read("$.unverified")
                + values.<Integer>read("$.suspended");
        counts.andExpect(jsonPath("$.total").value(sum));

        UUID admin = jdbc.queryForObject("select id from app_user where account_type = 'ADMIN' limit 1", UUID.class);
        call(json(post(CANDIDATES + "/" + admin + "/suspend"), REASON), bearer).andExpect(status().isNotFound());
    }

    private ResultActions loginCandidate() throws Exception {
        return mvc.perform(json(post("/api/v1/auth/candidate/login"),
                "{\"email\": \"" + email + "\", \"password\": \"" + ADMIN_PASSWORD + "\"}"));
    }
}
