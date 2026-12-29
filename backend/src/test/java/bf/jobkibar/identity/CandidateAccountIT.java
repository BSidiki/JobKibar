package bf.jobkibar.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class CandidateAccountIT extends IntegrationTest {

    private static final String PASSWORD = "motdepas";
    /** Une adresse IP par test : les limites par adresse sont partagées entre les classes. */
    private static final AtomicInteger ADDRESSES = new AtomicInteger();

    private final String email = UUID.randomUUID() + "@test.jobkibar";
    private final String address = "192.0.2." + ADDRESSES.incrementAndGet();

    @AfterEach
    void cleanUp() {
        deleteInsertedNotices();
    }

    @Test
    @DisplayName("Un candidat s'inscrit avec son seul e-mail, puis se connecte")
    void registersThenLogsIn() throws Exception {
        signUp(email.toUpperCase(), PASSWORD).andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.fullName").isEmpty())
                .andExpect(jsonPath("$.user.roles", contains("CANDIDATE")))
                .andExpect(jsonPath("$.refreshExpiresIn").value(90 * 24 * 3600));
        signIn(PASSWORD).andExpect(status().isOk());
        signIn("autre-mot").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        signUp(email, PASSWORD).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select password_hash from app_user where email = ?", String.class, email))
                .startsWith("$2");
    }

    @Test
    @DisplayName("Le prénom est facultatif, se change et s'efface")
    void introducesHimself() throws Exception {
        ResultActions registered = mvc.perform(from(json(post("/api/v1/auth/candidate/register"),
                "{\"email\": \"" + email + "\", \"password\": \"" + PASSWORD + "\", \"fullName\": \" Awa \"}")));
        registered.andExpect(status().isCreated()).andExpect(jsonPath("$.user.fullName").value("Awa"));
        String bearer = bearer(registered);
        String name = "/api/v1/candidate/account/name";
        call(json(put(name), "{\"fullName\": \"Mariam\"}"), bearer).andExpect(status().isNoContent());
        signIn(PASSWORD).andExpect(jsonPath("$.user.fullName").value("Mariam"));
        call(json(put(name), "{\"fullName\": \" \"}"), bearer).andExpect(status().isNoContent());
        signIn(PASSWORD).andExpect(jsonPath("$.user.fullName").isEmpty());
        call(json(put(name), "{\"fullName\": \"" + "a".repeat(61) + "\"}"), bearer)
                .andExpect(status().isBadRequest());
        assertUnauthenticated(mvc.perform(json(put(name), "{\"fullName\": \"Awa\"}")));
        call(json(put(name), "{\"fullName\": \"Awa\"}"), bearerFor(Roles.SUPER_ADMIN)).andExpect(status().isForbidden());
    }

    @Test
    void validatesRegistration() throws Exception {
        signUp("pas-un-email", PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("email"));
        signUp(email, "sept-7.").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"))
                .andExpect(jsonPath("$.errors[0].code").value("PasswordPolicy"));
    }

    @Test
    @DisplayName("Comptes candidat et administrateur sont séparés, même avec la même adresse e-mail")
    void isSeparateFromAdministration() throws Exception {
        String shared = createUser(Roles.ADMIN_RECRUITMENT);
        ResultActions registered = signUp(shared, PASSWORD).andExpect(status().isCreated());
        String candidate = bearer(registered);
        String id = read(registered, "$.user.id");

        login(shared, PASSWORD).andExpect(status().isUnauthorized());
        login(shared, ADMIN_PASSWORD).andExpect(status().isOk());
        for (String resource : new String[] {"notices", "users", "countries", "reports"}) {
            call(get("/api/v1/admin/" + resource), candidate).andExpect(status().isForbidden());
        }
        call(deletion(ADMIN_PASSWORD), bearerFor(Roles.SUPER_ADMIN)).andExpect(status().isForbidden());

        // La gestion des comptes ne montre ni ne modifie les candidats.
        String superAdmin = bearerFor(Roles.SUPER_ADMIN);
        call(get("/api/v1/admin/users").param("q", shared), superAdmin)
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].roles", contains("ADMIN_RECRUITMENT")));
        call(get("/api/v1/admin/users/" + id), superAdmin).andExpect(status().isNotFound());
        call(get("/api/v1/admin/users/" + id + "/history"), superAdmin).andExpect(status().isNotFound());
        call(post("/api/v1/admin/users/" + id + "/reset-password"), superAdmin).andExpect(status().isNotFound());
        call(post("/api/v1/admin/users/" + id + "/deactivate"), superAdmin).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Un renouvellement dont la réponse s'est perdue peut être repris")
    void resumesLostRefresh() throws Exception {
        String first = refreshToken(signUp(email, PASSWORD));
        String lost = refreshToken(refresh(first).andExpect(status().isOk()));
        String second = refreshToken(refresh(first).andExpect(status().isOk()));
        String received = refreshToken(refresh(first).andExpect(status().isOk()));
        assertThat(received).isNotEqualTo(second);

        String next = refreshToken(refresh(received).andExpect(status().isOk()));

        // Le successeur a servi : l'ancien jeton révèle maintenant un vol, et toute la session est fermée.
        refresh(first).andExpect(status().isUnauthorized());
        refresh(next).andExpect(status().isUnauthorized());
        refresh(lost).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un successeur remplacé ne peut plus servir")
    void replacedSuccessorClosesSession() throws Exception {
        String first = refreshToken(signUp(email, PASSWORD));
        String replaced = refreshToken(refresh(first));
        String current = refreshToken(refresh(first));

        refresh(replaced).andExpect(status().isUnauthorized());
        refresh(current).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Après la déconnexion, un ancien jeton ne rouvre pas la session")
    void logoutIsFinal() throws Exception {
        String first = refreshToken(signUp(email, PASSWORD));
        String second = refreshToken(refresh(first));
        mvc.perform(json(post("/api/v1/auth/logout"), "{\"refreshToken\": \"" + second + "\"}"))
                .andExpect(status().isNoContent());
        refresh(first).andExpect(status().isUnauthorized());
        refresh(second).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Changer de mot de passe suit la règle des candidats et garde cette session")
    void changesPassword() throws Exception {
        ResultActions session = signUp(email, PASSWORD);
        changePassword(bearer(session), PASSWORD, "court").andExpect(status().isBadRequest());
        ResultActions changed = changePassword(bearer(session), PASSWORD, "nouveau8")
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.roles", contains("CANDIDATE")));
        refresh(refreshToken(session)).andExpect(status().isUnauthorized());
        refresh(refreshToken(changed)).andExpect(status().isOk());
        signIn("nouveau8").andExpect(status().isOk());
    }

    @Test
    @DisplayName("Supprimer son compte efface tout, avec le mot de passe seulement")
    void deletesAccount() throws Exception {
        ResultActions session = signUp(email, PASSWORD);
        String bearer = bearer(session);
        UUID id = UUID.fromString(read(session, "$.user.id"));
        changePassword(bearer, PASSWORD, "nouveau8").andExpect(status().isOk());
        bearer = bearer(signIn("nouveau8"));
        call(put("/api/v1/candidate/favorites/" + insertNotice("Avis gardé", "PUBLIE", "null")), bearer)
                .andExpect(status().isNoContent());

        call(deletion("mauvais-mot"), bearer).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"))
                .andExpect(jsonPath("$.errors[0].code").value("WrongPassword"));
        call(deletion("nouveau8"), bearer).andExpect(status().isNoContent());

        for (String sql : new String[] {"app_user where id", "refresh_token where user_id",
                "favorite_notice where user_id", "app_user_event where user_id"}) {
            assertThat(jdbc.queryForObject("select count(*) from " + sql + " = ?", Integer.class, id)).isZero();
        }
        assertUnauthenticated(call(get("/api/v1/candidate/favorites"), bearer));
        signIn("nouveau8").andExpect(status().isUnauthorized());
        signUp(email, PASSWORD).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Trop d'inscriptions depuis une même adresse : refus avec le délai d'attente")
    void limitsRegistrations() throws Exception {
        signUp(email, PASSWORD).andExpect(status().isCreated());
        for (int i = 1; i < 30; i++) {
            signUp(email, PASSWORD).andExpect(status().isConflict());
        }
        signUp(UUID.randomUUID() + "@test.jobkibar", PASSWORD).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    private ResultActions signUp(String email, String password) throws Exception {
        return mvc.perform(from(credentials("/api/v1/auth/candidate/register", email, password)));
    }

    private ResultActions signIn(String password) throws Exception {
        return mvc.perform(from(credentials("/api/v1/auth/candidate/login", email, password)));
    }

    private MockHttpServletRequestBuilder from(MockHttpServletRequestBuilder request) {
        return request.with(http -> {
            http.setRemoteAddr(address);
            return http;
        });
    }

    private static MockHttpServletRequestBuilder credentials(String path, String email, String password) {
        return json(post(path), "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}");
    }

    private static MockHttpServletRequestBuilder deletion(String password) {
        return json(post("/api/v1/candidate/account/deletion"), "{\"password\": \"" + password + "\"}");
    }

    private static String bearer(ResultActions session) throws Exception {
        return "Bearer " + read(session, "$.accessToken");
    }

    private static String refreshToken(ResultActions session) throws Exception {
        return read(session, "$.refreshToken");
    }
}
