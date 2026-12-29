package bf.jobkibar.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.identity.domain.AccountType;
import bf.jobkibar.support.IntegrationTest;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class UserAdministrationIT extends IntegrationTest {

    private static final String USERS = "/api/v1/admin/users";
    private static final String NOTICES = "/api/v1/admin/notices";

    private String superAdmin;

    @BeforeEach
    void signIn() throws Exception {
        superAdmin = bearerFor(Roles.SUPER_ADMIN);
    }

    @Test
    @DisplayName("Un compte créé reçoit un mot de passe provisoire, qui n'ouvre que son propre remplacement")
    void createsAccountWithTemporaryPassword() throws Exception {
        String email = newEmail();
        ResultActions created = call(json(post(USERS), user(email.toUpperCase(), "Awa Traoré",
                Roles.ADMIN_RECRUITMENT)), superAdmin)
                .andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.roles", contains("ADMIN_RECRUITMENT")))
                .andExpect(jsonPath("$.user.active").value(true))
                .andExpect(jsonPath("$.user.temporaryPasswordExpiresAt").isNotEmpty())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
        String temporary = read(created, "$.temporaryPassword");
        assertThat(temporary).matches("([a-z2-9]{4}-){3}[a-z2-9]{4}");

        ResultActions login = login(email, temporary).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));
        String limited = "Bearer " + read(login, "$.accessToken");
        call(get(NOTICES), limited).andExpect(status().isForbidden());

        ResultActions changed = changePassword(limited, temporary, "un-mot-de-passe-choisi")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(false));
        call(get(NOTICES), "Bearer " + read(changed, "$.accessToken")).andExpect(status().isOk());
        assertUnauthenticated(call(get(NOTICES), limited));
        login(email, temporary).andExpect(status().isUnauthorized());
        login(email, "un-mot-de-passe-choisi").andExpect(status().isOk());

        call(get(USERS + "/" + idOf(email) + "/history"), superAdmin)
                .andExpect(jsonPath("$.content[*].action", contains("CHANGE_PASSWORD", "CREATE")))
                .andExpect(jsonPath("$.content[0].actorName").value("Awa Traoré"))
                .andExpect(jsonPath("$.content[1].detail").value("Rôles : Administrateur recrutement"));
    }

    @Test
    @DisplayName("Un mot de passe provisoire expiré est refusé, avec une explication")
    void rejectsExpiredTemporaryPassword() throws Exception {
        String email = newEmail();
        String temporary = read(create(email).andExpect(status().isCreated()), "$.temporaryPassword");
        jdbc.update("update app_user set temporary_password_expires_at = now() where email = ?", email);

        login(email, temporary).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.detail").value(containsString("a expiré")));
    }

    @Test
    void validatesAccount() throws Exception {
        call(json(post(USERS), "{\"email\": \"non\", \"fullName\": \" \", \"roles\": []}"), superAdmin)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("email", "fullName", "roles")));
        call(json(post(USERS), user(newEmail(), "Awa", "ADMIN_INCONNU")), superAdmin)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("roles"));
        create(ADMIN_EMAIL).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Un compte utilise déjà cette adresse e-mail."));
        call(get(USERS + "/" + UUID.randomUUID()), superAdmin).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Seul un SUPER_ADMIN gère les comptes")
    void otherRolesAreForbidden() throws Exception {
        String target = USERS + "/" + idOf(createUser(Roles.ADMIN_RECRUITMENT));
        for (String role : List.of(Roles.ADMIN_RECRUITMENT, Roles.ADMIN_COMMERCIAL)) {
            String bearer = bearerFor(role);
            for (MockHttpServletRequestBuilder request : List.of(
                    get(USERS), get(target), get(target + "/history"),
                    json(post(USERS), user(newEmail(), "Awa", Roles.SUPER_ADMIN)),
                    json(put(target), user(newEmail(), "Awa", Roles.SUPER_ADMIN)),
                    post(target + "/deactivate"), post(target + "/reactivate"), post(target + "/reset-password"))) {
                call(request, bearer).andExpect(status().isForbidden());
            }
        }
    }

    @Test
    @DisplayName("Un changement de rôles s'applique aussitôt et la session se poursuit")
    void roleChangeAppliesImmediately() throws Exception {
        String email = createUser(Roles.ADMIN_RECRUITMENT);
        ResultActions login = login(email, ADMIN_PASSWORD);
        String bearer = "Bearer " + read(login, "$.accessToken");
        call(get(NOTICES), bearer).andExpect(status().isOk());

        String newEmail = newEmail();
        call(json(put(USERS + "/" + idOf(email)), user(newEmail, "Nouveau nom", Roles.ADMIN_COMMERCIAL)), superAdmin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(newEmail))
                .andExpect(jsonPath("$.roles", contains("ADMIN_COMMERCIAL")));

        assertUnauthenticated(call(get(NOTICES), bearer));
        ResultActions refreshed = refresh(read(login, "$.refreshToken")).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.roles", contains("ADMIN_COMMERCIAL")));
        call(get(NOTICES), "Bearer " + read(refreshed, "$.accessToken")).andExpect(status().isForbidden());
        call(get(USERS + "/" + idOf(newEmail) + "/history"), superAdmin)
                .andExpect(jsonPath("$.content[0].action").value("UPDATE"))
                .andExpect(jsonPath("$.content[0].detail").value("Nom : Compte de test → Nouveau nom\nE-mail : " + email
                        + " → " + newEmail + "\nRôles : Administrateur recrutement → Administrateur commercial"));
    }

    @Test
    @DisplayName("La désactivation coupe aussitôt l'accès ; la réactivation ne rouvre pas les anciennes sessions")
    void deactivationIsImmediate() throws Exception {
        String email = createUser(Roles.ADMIN_RECRUITMENT);
        String target = USERS + "/" + idOf(email);
        ResultActions login = login(email, ADMIN_PASSWORD);
        String bearer = "Bearer " + read(login, "$.accessToken");

        call(post(target + "/deactivate"), superAdmin).andExpect(jsonPath("$.active").value(false));
        assertUnauthenticated(call(get(NOTICES), bearer));
        login(email, ADMIN_PASSWORD).andExpect(status().isUnauthorized());

        call(post(target + "/reactivate"), superAdmin).andExpect(jsonPath("$.active").value(true));
        assertUnauthenticated(call(get(NOTICES), bearer));
        refresh(read(login, "$.refreshToken")).andExpect(status().isUnauthorized());
        login(email, ADMIN_PASSWORD).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Remettre un mot de passe provisoire ferme les sessions et retire l'ancien mot de passe")
    void resetsPassword() throws Exception {
        String email = createUser(Roles.ADMIN_RECRUITMENT);
        ResultActions login = login(email, ADMIN_PASSWORD);

        String temporary = read(call(post(USERS + "/" + idOf(email) + "/reset-password"), superAdmin)
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store")), "$.temporaryPassword");

        assertUnauthenticated(call(get(NOTICES), "Bearer " + read(login, "$.accessToken")));
        refresh(read(login, "$.refreshToken")).andExpect(status().isUnauthorized());
        login(email, ADMIN_PASSWORD).andExpect(status().isUnauthorized());
        login(email, temporary).andExpect(jsonPath("$.user.mustChangePassword").value(true));
    }

    @Test
    @DisplayName("On ne peut ni se désactiver, ni changer ses propres rôles, ni se réinitialiser")
    void protectsOwnAccount() throws Exception {
        String email = createUser(Roles.SUPER_ADMIN);
        String own = USERS + "/" + idOf(email);
        String bearer = "Bearer " + read(login(email, ADMIN_PASSWORD), "$.accessToken");

        call(post(own + "/deactivate"), bearer).andExpect(status().isConflict());
        call(post(own + "/reset-password"), bearer).andExpect(status().isConflict());
        call(json(put(own), user(email, "Moi", Roles.ADMIN_RECRUITMENT)), bearer).andExpect(status().isConflict());
        call(json(put(own), user(email, "Nouveau nom", Roles.SUPER_ADMIN)), bearer)
                .andExpect(jsonPath("$.fullName").value("Nouveau nom"));
        call(get(own), bearer).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Deux derniers SUPER_ADMIN qui se désactivent au même instant : il en reste toujours un")
    void keepsOneSuperAdmin() throws Exception {
        List<UUID> others = jdbc.queryForList("select u.id from app_user u join app_user_role ur on ur.user_id = u.id"
                + " join app_role r on r.id = ur.role_id where r.code = 'SUPER_ADMIN' and u.enabled", UUID.class);
        others.forEach(id -> jdbc.update("update app_user set enabled = false where id = ?", id));
        try {
            for (int i = 0; i < 5; i++) {
                String first = createUser(Roles.SUPER_ADMIN);
                String second = createUser(Roles.SUPER_ADMIN);
                String firstBearer = "Bearer " + read(login(first, ADMIN_PASSWORD), "$.accessToken");
                String secondBearer = "Bearer " + read(login(second, ADMIN_PASSWORD), "$.accessToken");
                CompletableFuture<Integer> one = deactivateLater(second, firstBearer);
                CompletableFuture<Integer> two = deactivateLater(first, secondBearer);

                assertThat(List.of(one.join(), two.join())).containsOnlyOnce(200);
                assertThat(jdbc.update("update app_user set enabled = false where email in (?, ?) and enabled",
                        first, second)).isEqualTo(1);
            }
        } finally {
            others.forEach(id -> jdbc.update("update app_user set enabled = true where id = ?", id));
        }
    }

    @Test
    void searchesAccounts() throws Exception {
        String marker = UUID.randomUUID().toString();
        call(json(post(USERS), user(marker + "@test.jobkibar", "Zénabou " + marker, Roles.ADMIN_COMMERCIAL)), superAdmin)
                .andExpect(status().isCreated());

        search("zenabou " + marker, "ADMIN_COMMERCIAL", "true").andExpect(jsonPath("$.totalElements").value(1));
        search(marker + "@TEST", "", "").andExpect(jsonPath("$.totalElements").value(1));
        search(marker, "SUPER_ADMIN", "").andExpect(jsonPath("$.totalElements").value(0));
        search(marker, "", "false").andExpect(jsonPath("$.totalElements").value(0));
        call(get(USERS).param("sort", "passwordHash"), superAdmin).andExpect(status().isBadRequest());
    }

    private ResultActions search(String text, String role, String active) throws Exception {
        return call(get(USERS).param("q", text).param("role", role).param("active", active), superAdmin)
                .andExpect(status().isOk());
    }

    private CompletableFuture<Integer> deactivateLater(String email, String bearer) {
        UUID id = idOf(email);
        return CompletableFuture.supplyAsync(() -> {
            try {
                return call(post(USERS + "/" + id + "/deactivate"), bearer).andReturn().getResponse().getStatus();
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    private ResultActions create(String email) throws Exception {
        return call(json(post(USERS), user(email, "Compte de test", Roles.ADMIN_RECRUITMENT)), superAdmin);
    }

    private UUID idOf(String email) {
        return users.findByTypeAndEmail(AccountType.ADMIN, email).orElseThrow().getId();
    }

    private static String newEmail() {
        return UUID.randomUUID() + "@test.jobkibar";
    }

    private static String user(String email, String fullName, String role) {
        return "{\"email\": \"" + email + "\", \"fullName\": \"" + fullName + "\", \"roles\": [\"" + role + "\"]}";
    }
}
