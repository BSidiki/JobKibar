package bf.jobkibar.common;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.JwtProperties;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.identity.domain.AccountType;
import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.support.IntegrationTest;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class AccessControlIT extends IntegrationTest {

    @Autowired
    private JwtProperties jwtProperties;

    @ParameterizedTest
    @ValueSource(strings = {"countries", "categories", "organizations", "sources", "notices", "reports", "users", "premium/plans",
        "advertisers", "campaigns", "dashboard", "collection", "commercial", "payments",
        "premium/subscriptions", "premium/deposits", "premium/deposit-accounts", "candidates", "settings", "inconnu"})
    void anonymousCannotReadAdministration(String resource) throws Exception {
        assertUnauthenticated(mvc.perform(get("/api/v1/admin/" + resource)));
        assertUnauthenticated(mvc.perform(json(post("/api/v1/admin/" + resource), "{}")));
        assertUnauthenticated(mvc.perform(json(put("/api/v1/admin/" + resource + "/" + UUID.randomUUID()), "{}")));
    }

    @Test
    @DisplayName("Jeton illisible, expiré, falsifié ou d'un autre émetteur : refusé")
    void rejectsInvalidTokens() throws Exception {
        String issuer = jwtProperties.issuer();
        Instant valid = Instant.now().plusSeconds(600);

        callWith(token(jwtProperties.secret(), issuer, valid)).andExpect(status().isOk());

        assertUnauthenticated(callWith("n-importe-quoi"));
        assertUnauthenticated(callWith(token(jwtProperties.secret(), issuer, Instant.now().minusSeconds(600))));
        assertUnauthenticated(callWith(token("une-autre-cle-de-signature-assez-longue", issuer, valid)));
        assertUnauthenticated(callWith(token(jwtProperties.secret(), "autre-emetteur", valid)));
    }

    @Test
    void commercialAdminCannotManageReferences() throws Exception {
        String bearer = bearerFor(Roles.ADMIN_COMMERCIAL);
        for (String resource : List.of("countries", "categories", "organizations", "sources")) {
            assertForbidden(mvc.perform(get("/api/v1/admin/" + resource).header("Authorization", bearer)));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {Roles.ADMIN_RECRUITMENT, Roles.ADMIN_COMMERCIAL})
    void onlySuperAdminSeesCandidatesAndSettings(String role) throws Exception {
        String bearer = bearerFor(role);
        for (String resource : List.of("candidates", "candidates/counts", "settings")) {
            assertForbidden(mvc.perform(get("/api/v1/admin/" + resource).header("Authorization", bearer)));
        }
    }

    @Test
    @DisplayName("L'administrateur recrutement lit les pays, sans pouvoir les modifier")
    void recruitmentAdminCannotChangeCountries() throws Exception {
        String bearer = bearerFor(Roles.ADMIN_RECRUITMENT);
        String country = "{\"code\": \"TG\", \"nameFr\": \"Togo\", \"nameEn\": \"Togo\", \"active\": true}";

        mvc.perform(get("/api/v1/admin/countries").header("Authorization", bearer)).andExpect(status().isOk());
        assertForbidden(mvc.perform(
                json(post("/api/v1/admin/countries"), country).header("Authorization", bearer)));
        assertForbidden(mvc.perform(
                json(put("/api/v1/admin/countries/" + UUID.randomUUID()), country).header("Authorization", bearer)));
    }

    @Test
    @DisplayName("Les référentiels publics se lisent sans compte et sans donnée d'administration")
    void publicReferencesAreOpen() throws Exception {
        mvc.perform(get("/api/v1/public/countries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].code", contains("BF", "ML", "NE")))
                .andExpect(jsonPath("$.content[0].nameFr").value("Burkina Faso"))
                .andExpect(jsonPath("$.content[0].id").doesNotExist())
                .andExpect(jsonPath("$.totalElements").value(3));
        mvc.perform(get("/api/v1/public/countries").param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/v1/public/categories")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un jeton périmé n'empêche ni la consultation publique ni la connexion")
    void staleTokenDoesNotBlockPublicRoutes() throws Exception {
        mvc.perform(get("/api/v1/public/countries").header("Authorization", "Bearer perime"))
                .andExpect(status().isOk());
    }

    @Test
    void healthIsPublicAndMinimal() throws Exception {
        mvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.length()").value(1));
        assertUnauthenticated(mvc.perform(get("/actuator/env")));
    }

    @Test
    @DisplayName("La documentation OpenAPI est désactivée hors développement")
    void openApiIsDisabledByDefault() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
    }

    private ResultActions callWith(String token) throws Exception {
        return mvc.perform(get("/api/v1/admin/countries").header("Authorization", "Bearer " + token));
    }

    private String token(String secret, String issuer, Instant expiresAt) throws Exception {
        AppUser admin = users.findByTypeAndEmail(AccountType.ADMIN, ADMIN_EMAIL).orElseThrow();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(admin.getId().toString())
                .claim("ver", admin.getTokenVersion())
                .claim("roles", List.of(Roles.SUPER_ADMIN))
                .expirationTime(Date.from(expiresAt))
                .build());
        jwt.sign(new MACSigner(secret));
        return jwt.serialize();
    }

    private static void assertForbidden(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }
}
