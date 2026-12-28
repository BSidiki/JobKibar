package bf.jobkibar.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class PasswordChangeIT extends IntegrationTest {

    private static final String NEW_PASSWORD = "une-nouvelle-phrase";

    @Test
    @DisplayName("Changer son mot de passe garde cette session et ferme toutes les autres")
    void closesOtherSessions() throws Exception {
        String email = createUser(Roles.ADMIN_COMMERCIAL);
        ResultActions other = login(email, ADMIN_PASSWORD);
        String bearer = bearerOf(login(email, ADMIN_PASSWORD));

        ResultActions changed = changePassword(bearer, ADMIN_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());

        assertUnauthenticated(changePassword(bearer, NEW_PASSWORD, "encore-une-autre-phrase"));
        assertUnauthenticated(changePassword(bearerOf(other), NEW_PASSWORD, "encore-une-autre-phrase"));
        refresh(read(other, "$.refreshToken")).andExpect(status().isUnauthorized());
        refresh(read(changed, "$.refreshToken")).andExpect(status().isOk());
        login(email, ADMIN_PASSWORD).andExpect(status().isUnauthorized());
        login(email, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void refusesUnacceptablePasswords() throws Exception {
        String bearer = bearerFor(Roles.ADMIN_RECRUITMENT);
        assertRefused(changePassword(bearer, "", NEW_PASSWORD), "currentPassword");
        assertRefused(changePassword(bearer, ADMIN_PASSWORD, "trop-court"), "newPassword");
        assertRefused(changePassword(bearer, ADMIN_PASSWORD, "é".repeat(37)), "newPassword");
        assertRefused(changePassword(bearer, ADMIN_PASSWORD, ADMIN_PASSWORD), "newPassword");
        assertRefused(changePassword(bearer, "mauvais-mot-de-passe", NEW_PASSWORD), "currentPassword");
        mvc.perform(get("/api/v1/admin/notices").header("Authorization", bearer)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un jeton volé ne permet pas de deviner le mot de passe actuel")
    void throttlesGuesses() throws Exception {
        String bearer = bearerFor(Roles.ADMIN_RECRUITMENT);
        for (int i = 0; i < 5; i++) {
            assertRefused(changeFrom("203.0.113.40", bearer, "mauvais-mot-de-passe"), "currentPassword");
        }
        changeFrom("203.0.113.40", bearer, ADMIN_PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void requiresAuthentication() throws Exception {
        assertUnauthenticated(mvc.perform(json(post("/api/v1/account/password"), "{}")));
    }

    private ResultActions changeFrom(String address, String bearer, String current) throws Exception {
        return mvc.perform(passwordChange(bearer, current, NEW_PASSWORD).with(request -> {
            request.setRemoteAddr(address);
            return request;
        }));
    }

    private static String bearerOf(ResultActions login) throws Exception {
        return "Bearer " + read(login, "$.accessToken");
    }

    private static void assertRefused(ResultActions result, String field) throws Exception {
        result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value(field));
    }
}
