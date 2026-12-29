package bf.jobkibar.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.infrastructure.AppRoleRepository;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Application complète sur un vrai PostgreSQL et un vrai serveur S3. Contexte et conteneurs sont partagés entre les
 * classes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestConfiguration.class, StorageTestConfiguration.class})
public abstract class IntegrationTest {

    protected static final String ADMIN_EMAIL = "admin@test.jobkibar";
    protected static final String ADMIN_PASSWORD = "mot-de-passe-de-test";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected AppUserRepository users;
    @Autowired
    private AppRoleRepository roles;
    @Autowired
    private PasswordEncoder passwordEncoder;

    /** Crée un compte à usage unique portant ce rôle et renvoie son e-mail. */
    protected String createUser(String roleCode) {
        String email = UUID.randomUUID() + "@test.jobkibar";
        users.save(new AppUser(email, passwordEncoder.encode(ADMIN_PASSWORD), "Compte de test",
                Set.of(roles.findByCode(roleCode).orElseThrow())));
        return email;
    }

    protected ResultActions login(String email, String password) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/login"),
                "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}"));
    }

    /** Valeur de l'en-tête Authorization, obtenue par une véritable connexion. */
    protected String bearerFor(String roleCode) throws Exception {
        return "Bearer " + read(login(createUser(roleCode), ADMIN_PASSWORD).andExpect(status().isOk()), "$.accessToken");
    }

    /** Requête portant cet en-tête Authorization. */
    protected ResultActions call(AbstractMockHttpServletRequestBuilder<?> request, String bearer) throws Exception {
        return mvc.perform(request.header("Authorization", bearer));
    }

    protected ResultActions refresh(String token) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/refresh"), "{\"refreshToken\": \"" + token + "\"}"));
    }

    protected ResultActions changePassword(String bearer, String current, String replacement) throws Exception {
        return mvc.perform(passwordChange(bearer, current, replacement));
    }

    protected static MockHttpServletRequestBuilder passwordChange(String bearer, String current, String replacement) {
        return json(post("/api/v1/account/password"),
                "{\"currentPassword\": \"" + current + "\", \"newPassword\": \"" + replacement + "\"}")
                .header("Authorization", bearer);
    }

    protected static void assertUnauthenticated(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    protected static String read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
