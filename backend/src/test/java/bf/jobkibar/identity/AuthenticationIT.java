package bf.jobkibar.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class AuthenticationIT extends IntegrationTest {

    @Test
    @DisplayName("Le SUPER_ADMIN créé au démarrage se connecte et accède à l'administration")
    void bootstrappedAdminLogsIn() throws Exception {
        ResultActions login = login("ADMIN@test.jobkibar", ADMIN_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.email").value(ADMIN_EMAIL))
                .andExpect(jsonPath("$.user.roles", contains("SUPER_ADMIN")));

        mvc.perform(get("/api/v1/admin/countries").header("Authorization", "Bearer " + read(login, "$.accessToken")))
                .andExpect(status().isOk());

        AppUser admin = users.findByEmail(ADMIN_EMAIL).orElseThrow();
        assertThat(admin.getPasswordHash()).startsWith("$2").doesNotContain(ADMIN_PASSWORD);
        assertThat(admin.getLastLoginAt()).isNotNull();
    }

    @Test
    @DisplayName("Mot de passe faux, compte inconnu et compte désactivé donnent la même réponse")
    void rejectsInvalidCredentialsUniformly() throws Exception {
        String disabledEmail = createUser(Roles.ADMIN_RECRUITMENT);
        disable(disabledEmail);

        assertInvalidCredentials(login(ADMIN_EMAIL, "mauvais-mot-de-passe"));
        assertInvalidCredentials(login("inconnu@test.jobkibar", ADMIN_PASSWORD));
        assertInvalidCredentials(login(disabledEmail, ADMIN_PASSWORD));
    }

    @Test
    void validatesLoginPayload() throws Exception {
        login("pas-un-email", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("email", "password")));
    }

    @Test
    @DisplayName("Le renouvellement remplace la paire de jetons")
    void refreshRotatesTokens() throws Exception {
        String first = refreshTokenOf(createUser(Roles.ADMIN_RECRUITMENT));

        ResultActions refreshed = refresh(first).andExpect(status().isOk());
        assertThat(read(refreshed, "$.refreshToken")).isNotEqualTo(first);
        mvc.perform(get("/api/v1/admin/sources")
                        .header("Authorization", "Bearer " + read(refreshed, "$.accessToken")))
                .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select count(*) from refresh_token where token_hash = ?", Integer.class, first))
                .as("le jeton n'est jamais enregistré en clair").isZero();
    }

    @Test
    @DisplayName("Réutiliser un jeton déjà échangé révoque aussi son successeur")
    void refreshReuseRevokesFamily() throws Exception {
        String first = refreshTokenOf(createUser(Roles.ADMIN_RECRUITMENT));
        String second = read(refresh(first).andExpect(status().isOk()), "$.refreshToken");

        assertInvalidRefresh(refresh(first));
        assertInvalidRefresh(refresh(second));
    }

    @Test
    void refreshRejectsUnknownExpiredAndDisabled() throws Exception {
        assertInvalidRefresh(refresh("jeton-inconnu"));

        String expiredEmail = createUser(Roles.ADMIN_RECRUITMENT);
        String expired = refreshTokenOf(expiredEmail);
        jdbc.update("update refresh_token set expires_at = now() - interval '1 second' where user_id = ?",
                users.findByEmail(expiredEmail).orElseThrow().getId());
        assertInvalidRefresh(refresh(expired));

        String disabledEmail = createUser(Roles.ADMIN_RECRUITMENT);
        String token = refreshTokenOf(disabledEmail);
        disable(disabledEmail);
        assertInvalidRefresh(refresh(token));
    }

    @Test
    @DisplayName("La déconnexion révoque la session, sans toucher aux autres connexions du compte")
    void logoutRevokesOnlyThisSession() throws Exception {
        String email = createUser(Roles.ADMIN_RECRUITMENT);
        String token = refreshTokenOf(email);
        String otherSession = refreshTokenOf(email);

        logout(token).andExpect(status().isNoContent());

        assertInvalidRefresh(refresh(token));
        refresh(otherSession).andExpect(status().isOk());
        logout("jeton-inconnu").andExpect(status().isNoContent());
        logout("").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Après cinq échecs, la connexion est fermée à cette adresse, même avec le bon mot de passe")
    void throttlesRepeatedFailures() throws Exception {
        String email = createUser(Roles.ADMIN_RECRUITMENT);
        for (int i = 0; i < 5; i++) {
            assertInvalidCredentials(loginFrom("203.0.113.7", email, "mauvais-mot-de-passe"));
        }
        loginFrom("203.0.113.7", email, ADMIN_PASSWORD).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"))
                .andExpect(jsonPath("$.detail").value("Trop de tentatives de connexion. Réessayez dans 15 minutes."));
        loginFrom("203.0.113.8", email, ADMIN_PASSWORD).andExpect(status().isOk());
    }

    private ResultActions loginFrom(String address, String email, String password) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/login"),
                "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}")
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                }));
    }

    private void disable(String email) {
        AppUser user = users.findByEmail(email).orElseThrow();
        user.disable();
        users.save(user);
    }

    private String refreshTokenOf(String email) throws Exception {
        return read(login(email, ADMIN_PASSWORD).andExpect(status().isOk()), "$.refreshToken");
    }

    private ResultActions refresh(String token) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/refresh"), "{\"refreshToken\": \"" + token + "\"}"));
    }

    private ResultActions logout(String token) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/logout"), "{\"refreshToken\": \"" + token + "\"}"));
    }

    private static void assertInvalidCredentials(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.detail").value("Adresse e-mail ou mot de passe incorrect."));
    }

    private static void assertInvalidRefresh(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }
}
