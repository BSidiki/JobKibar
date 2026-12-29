package bf.jobkibar.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.infrastructure.AppRoleRepository;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
 * Application complète sur un vrai PostgreSQL, un vrai serveur S3 et un vrai serveur SMTP. Contexte et conteneurs sont
 * partagés entre les classes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestConfiguration.class, StorageTestConfiguration.class, MailTestConfiguration.class})
public abstract class IntegrationTest {

    protected static final String ADMIN_EMAIL = "admin@test.jobkibar";
    protected static final String ADMIN_PASSWORD = "mot-de-passe-de-test";

    private final List<UUID> insertedNotices = new ArrayList<>();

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

    /** Insère directement un avis complet dans cet état et renvoie son identifiant. */
    protected String insertNotice(String title, String status, String deadline) {
        UUID organization = jdbc.queryForObject(
                "insert into organization (name) values (?) returning id", UUID.class, "Organisme " + UUID.randomUUID());
        UUID source = jdbc.queryForObject("insert into source (name, url) values (?, ?) returning id",
                UUID.class, "Source " + UUID.randomUUID(), "https://exemple.test/" + UUID.randomUUID());
        UUID id = jdbc.queryForObject("""
                insert into recruitment_notice (status, title, description, language, organization_id, country_id,
                    category_id, source_id, source_url, publication_date, deadline, validated_by, validated_at,
                    published_at)
                select '%s', ?, 'Texte', 'FR', ?, (select id from country where code = 'BF'),
                    (select id from category where code = 'SANTE_SOCIAL'), ?, 'https://exemple.test/avis/1',
                    current_date - 5, %s, (select id from app_user limit 1), now(), now()
                returning id
                """.formatted(status, deadline), UUID.class, title, organization, source);
        insertedNotices.add(id);
        return id.toString();
    }

    /**
     * Efface les avis insérés, avec leurs favoris. À appeler après chaque test non transactionnel : ces avis publiés
     * fausseraient les listes attendues par les autres classes.
     */
    protected void deleteInsertedNotices() {
        for (UUID id : insertedNotices) {
            Map<String, Object> notice = jdbc.queryForMap(
                    "select organization_id, source_id from recruitment_notice where id = ?", id);
            jdbc.update("delete from favorite_notice where notice_id = ?", id);
            jdbc.update("delete from recruitment_notice where id = ?", id);
            jdbc.update("delete from organization where id = ?", notice.get("organization_id"));
            jdbc.update("delete from source where id = ?", notice.get("source_id"));
        }
        insertedNotices.clear();
    }

    /** Crée un compte candidat à usage unique et renvoie la réponse, jetons compris. */
    protected ResultActions register(String email, String password) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/candidate/register"),
                "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}"));
    }

    protected String candidateBearer() throws Exception {
        return "Bearer " + read(register(UUID.randomUUID() + "@test.jobkibar", ADMIN_PASSWORD)
                .andExpect(status().isCreated()), "$.accessToken");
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
