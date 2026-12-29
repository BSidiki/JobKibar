package bf.jobkibar.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import bf.jobkibar.support.Mailbox;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class EmailCodeIT extends IntegrationTest {

    private static final String AUTH = "/api/v1/auth/candidate";
    private static final String VERIFICATION = "/api/v1/candidate/account/email-verification";
    private static final String PASSWORD = "motdepas";
    /** Une adresse IP par test : les limites par adresse sont partagées entre les classes. */
    private static final AtomicInteger ADDRESSES = new AtomicInteger();

    private final String email = UUID.randomUUID() + "@test.jobkibar";
    private final String address = "198.51.100." + ADDRESSES.incrementAndGet();

    @Autowired
    private Mailbox mailbox;

    private ResultActions session;
    private String bearer;

    @BeforeEach
    void signUp() throws Exception {
        session = perform(AUTH + "/register", "{\"email\": \"" + email + "\", \"password\": \"" + PASSWORD + "\", " + TERMS + "}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.user.emailVerified").value(false));
        bearer = "Bearer " + read(session, "$.accessToken");
    }

    @Test
    @DisplayName("Un candidat vérifie son adresse avec le code reçu")
    void verifiesAddress() throws Exception {
        assertThat(mailbox.textsFor(email)).isEmpty();
        requestVerification("fr").andExpect(status().isNoContent());
        assertThat(mailbox.textsFor(email)).singleElement().asString()
                .contains("vérifier votre adresse e-mail", "15 minutes").doesNotContain("http");
        String code = mailbox.lastCodeFor(email);
        assertThat(storedHash("VERIFICATION")).startsWith("$2").doesNotContain(code);

        verify("mauvais").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("code"))
                .andExpect(jsonPath("$.errors[0].code").value("InvalidCode"));
        verify(code.substring(0, 3) + " " + code.substring(3)).andExpect(status().isNoContent());

        refresh(read(session, "$.refreshToken")).andExpect(jsonPath("$.user.emailVerified").value(true));
        requestVerification("fr").andExpect(status().isConflict());
        verify("n'importe").andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Mot de passe oublié : le code ouvre une session et ferme toutes les autres")
    void resetsPassword() throws Exception {
        requestReset(email.toUpperCase(), "en").andExpect(status().isNoContent());
        assertThat(mailbox.textsFor(email)).singleElement().asString().contains("choose a new password");
        String code = mailbox.lastCodeFor(email);

        // Un mot de passe refusé ne coûte ni le code, ni un essai.
        reset(code, "court").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("PasswordPolicy"));
        ResultActions opened = reset(code, "nouveau8").andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.emailVerified").value(true));

        refresh(read(session, "$.refreshToken")).andExpect(status().isUnauthorized());
        assertUnauthenticated(requestVerification("fr"));
        refresh(read(opened, "$.refreshToken")).andExpect(status().isOk());
        signIn(PASSWORD).andExpect(status().isUnauthorized());
        signIn("nouveau8").andExpect(status().isOk());
        assertInvalid(reset(code, "encore-un"));
        assertThat(storedHash("PASSWORD_RESET")).isNull();
    }

    @Test
    @DisplayName("Une adresse sans compte candidat reçoit la même réponse, mais aucun e-mail")
    void hidesUnknownAddresses() throws Exception {
        String unknown = UUID.randomUUID() + "@test.jobkibar";
        String admin = createUser(Roles.SUPER_ADMIN);
        for (String other : new String[] {unknown, admin}) {
            requestReset(other, "fr").andExpect(status().isNoContent());
            assertThat(mailbox.textsFor(other)).isEmpty();
            assertInvalid(perform(AUTH + "/password-reset", resetBody(other, "123456", "nouveau8")));
        }
        login(admin, ADMIN_PASSWORD).andExpect(status().isOk());
        call(json(post(VERIFICATION + "/request"), "{}"), bearerFor(Roles.SUPER_ADMIN))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Après cinq essais faux, même le bon code est refusé")
    void limitsAttempts() throws Exception {
        requestReset(email, "fr");
        String code = mailbox.lastCodeFor(email);
        String wrong = code.equals("000000") ? "000001" : "000000";
        for (int i = 0; i < 5; i++) {
            assertInvalid(reset(wrong, "nouveau8"));
        }
        assertInvalid(reset(code, "nouveau8"));
        signIn(PASSWORD).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un code expire après 15 minutes et ne sert qu'à l'usage demandé")
    void expires() throws Exception {
        requestReset(email, "fr");
        String code = mailbox.lastCodeFor(email);
        verify(code).andExpect(status().isBadRequest());
        age("16 minutes");
        assertInvalid(reset(code, "nouveau8"));
    }

    @Test
    @DisplayName("Un nouveau code attend une minute, remplace l'ancien, et cinq partent au plus par jour")
    void limitsSending() throws Exception {
        requestVerification("fr").andExpect(status().isNoContent());
        requestVerification("fr").andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
        requestReset(email, "fr").andExpect(status().isNoContent());
        String first = mailbox.lastCodeFor(email);
        // Pour un mot de passe oublié, la limite est tue : elle révélerait que l'adresse a un compte.
        requestReset(email, "fr").andExpect(status().isNoContent());
        assertThat(mailbox.textsFor(email)).hasSize(2);

        for (int sent = 2; sent <= 6; sent++) {
            age("2 minutes");
            requestReset(email, "fr").andExpect(status().isNoContent());
        }
        assertThat(mailbox.textsFor(email)).hasSize(6);
        String last = mailbox.lastCodeFor(email);
        if (!first.equals(last)) {
            assertInvalid(reset(first, "nouveau8"));
        }

        age("1 day");
        requestReset(email, "fr").andExpect(status().isNoContent());
        assertThat(mailbox.textsFor(email)).hasSize(7);
        reset(mailbox.lastCodeFor(email), "nouveau8").andExpect(status().isOk());
    }

    @Test
    @DisplayName("Trop de demandes depuis une même adresse : refus avec le délai d'attente")
    void limitsRequestsByAddress() throws Exception {
        String unknown = UUID.randomUUID() + "@test.jobkibar";
        for (int i = 0; i < 20; i++) {
            requestReset(unknown, "fr").andExpect(status().isNoContent());
        }
        requestReset(unknown, "fr").andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
    }

    @Test
    void validatesRequests() throws Exception {
        requestReset("pas-un-email", "fr").andExpect(status().isBadRequest());
        requestReset(email, "de").andExpect(status().isBadRequest());
        assertThat(mailbox.textsFor(email)).isEmpty();
    }

    /** Fait comme si les codes de ce compte étaient partis plus tôt. */
    private void age(String interval) {
        jdbc.update("update email_code set sent_at = sent_at - ?::interval, period_started_at = period_started_at - "
                + "?::interval where user_id = (select id from app_user where email = ?)", interval, interval, email);
    }

    private String storedHash(String purpose) {
        return jdbc.queryForObject("select code_hash from email_code where purpose = ? and user_id = "
                + "(select id from app_user where email = ?)", String.class, purpose, email);
    }

    private ResultActions requestVerification(String language) throws Exception {
        return call(from(json(post(VERIFICATION + "/request"), "{\"language\": \"" + language + "\"}")), bearer);
    }

    private ResultActions verify(String code) throws Exception {
        return call(from(json(post(VERIFICATION), "{\"code\": \"" + code + "\"}")), bearer);
    }

    private ResultActions requestReset(String email, String language) throws Exception {
        return perform(AUTH + "/password-reset/request",
                "{\"email\": \"" + email + "\", \"language\": \"" + language + "\"}");
    }

    private ResultActions reset(String code, String password) throws Exception {
        return perform(AUTH + "/password-reset", resetBody(email, code, password));
    }

    private ResultActions signIn(String password) throws Exception {
        return perform(AUTH + "/login", "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}");
    }

    private static String resetBody(String email, String code, String password) {
        return "{\"email\": \"" + email + "\", \"code\": \"" + code + "\", \"newPassword\": \"" + password + "\"}";
    }

    private static void assertInvalid(ResultActions result) throws Exception {
        result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].code").value("InvalidCode"));
    }

    private ResultActions perform(String path, String body) throws Exception {
        return mvc.perform(from(json(post(path), body)));
    }

    private MockHttpServletRequestBuilder from(MockHttpServletRequestBuilder request) {
        return request.with(http -> {
            http.setRemoteAddr(address);
            return http;
        });
    }
}
