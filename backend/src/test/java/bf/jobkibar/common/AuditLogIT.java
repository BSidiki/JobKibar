package bf.jobkibar.common;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin : les requêtes MockMvc partagent sa transaction. */
@Transactional
class AuditLogIT extends IntegrationTest {

    private static final String AUDIT_LOG = "/api/v1/admin/audit-log";
    private static final String SOURCES = "/api/v1/admin/sources";

    private String bearer;
    private String actorId;

    @BeforeEach
    void logIn() throws Exception {
        ResultActions session = login(createUser(Roles.SUPER_ADMIN), ADMIN_PASSWORD);
        bearer = "Bearer " + read(session, "$.accessToken");
        actorId = read(session, "$.user.id");
    }

    @Test
    @DisplayName("Une source garde la trace de sa création et de chaque valeur changée")
    void recordsReferenceChanges() throws Exception {
        String id = read(call(json(post(SOURCES), source("Journal", false)), bearer)
                .andExpect(status().isCreated()), "$.id");
        call(json(put(SOURCES + "/" + id), source("Journal officiel", true)), bearer).andExpect(status().isOk());
        // Rien ne change : rien à consigner.
        call(json(put(SOURCES + "/" + id), source("Journal officiel", true)), bearer).andExpect(status().isOk());

        log("SOURCE")
                .andExpect(jsonPath("$.content[*].action", contains("UPDATE", "CREATE")))
                .andExpect(jsonPath("$.content[*].subjectId", everyItem(is(id))))
                .andExpect(jsonPath("$.content[*].subjectLabel", contains("Journal officiel", "Journal")))
                .andExpect(jsonPath("$.content[0].actorName").value("Compte de test"))
                .andExpect(jsonPath("$.content[0].detail")
                        .value("Nom : Journal → Journal officiel\nCollecte autorisée : non → oui"))
                .andExpect(jsonPath("$.content[1].detail").value(
                        "Nom : Journal\nAdresse : https://exemple.test/journal\nCollecte autorisée : non\nActif : oui"));
    }

    @Test
    @DisplayName("Une modification refusée ne laisse aucune trace")
    void ignoresRefusedChanges() throws Exception {
        call(json(post(SOURCES), source("Journal", false)), bearer).andExpect(status().isCreated());
        call(json(post(SOURCES), source("Doublon", false)), bearer).andExpect(status().isConflict());
        log("SOURCE").andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    @DisplayName("Le journal réunit connexions, comptes, avis et signalements traités")
    void gathersEveryHistory() throws Exception {
        log("ACCOUNT").andExpect(jsonPath("$.content[*].action", contains("LOGIN")));

        String created = read(call(json(post("/api/v1/admin/users"),
                "{\"email\": \"nouveau@test.jobkibar\", \"fullName\": \"Awa\", \"roles\": [\"ADMIN_RECRUITMENT\"]}"),
                bearer).andExpect(status().isCreated()), "$.user.id");
        log("ACCOUNT")
                .andExpect(jsonPath("$.content[0].action").value("CREATE"))
                .andExpect(jsonPath("$.content[0].subjectId").value(created))
                .andExpect(jsonPath("$.content[0].subjectLabel").value("Awa"));

        String notice = insertNotice("Infirmiers", "PUBLIE", "null");
        call(json(post("/api/v1/admin/notices/" + notice + "/transitions"),
                "{\"action\": \"SUSPEND\", \"version\": 0, \"comment\": \"À corriger\"}"), bearer)
                .andExpect(status().isOk());
        log("NOTICE")
                .andExpect(jsonPath("$.content[*].action", contains("SUSPEND")))
                .andExpect(jsonPath("$.content[0].subjectLabel").value("Infirmiers"))
                .andExpect(jsonPath("$.content[0].fromStatus").value("PUBLIE"))
                .andExpect(jsonPath("$.content[0].toStatus").value("SUSPENDU"))
                .andExpect(jsonPath("$.content[0].detail").value("À corriger"));

        UUID report = jdbc.queryForObject("insert into notice_report (notice_id, reason) values (?, 'LIEN')"
                + " returning id", UUID.class, UUID.fromString(notice));
        log("REPORT").andExpect(jsonPath("$.content", hasSize(0)));
        call(json(post("/api/v1/admin/reports/handling"),
                "{\"ids\": [\"" + report + "\"], \"outcome\": \"CORRIGE\"}"), bearer)
                .andExpect(status().is2xxSuccessful());
        log("REPORT")
                .andExpect(jsonPath("$.content[*].action", contains("CORRIGE")))
                .andExpect(jsonPath("$.content[0].subjectId").value(notice));
        call(get(AUDIT_LOG).param("type", "NOTICE", "REPORT").param("actorId", actorId), bearer)
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    @DisplayName("Les bornes de date sont incluses, et le tri se limite à la date")
    void filtersByDate() throws Exception {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        call(get(AUDIT_LOG).param("actorId", actorId).param("from", today.toString()).param("to", today.toString()),
                bearer).andExpect(jsonPath("$.content", hasSize(1)));
        call(get(AUDIT_LOG).param("actorId", actorId).param("to", today.minusDays(1).toString()), bearer)
                .andExpect(jsonPath("$.content", hasSize(0)));
        call(get(AUDIT_LOG).param("from", today.plusDays(1).toString()), bearer)
                .andExpect(jsonPath("$.content", hasSize(0)));
        call(get(AUDIT_LOG).param("from", "hier"), bearer).andExpect(status().isBadRequest());
        call(get(AUDIT_LOG).param("sort", "detail"), bearer).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Seul un super administrateur lit le journal ; la connexion d'un candidat n'y figure pas")
    void protectsTheLog() throws Exception {
        assertUnauthenticated(mvc.perform(get(AUDIT_LOG)));
        call(get(AUDIT_LOG), bearerFor(Roles.ADMIN_RECRUITMENT)).andExpect(status().isForbidden());
        call(get(AUDIT_LOG), bearerFor(Roles.ADMIN_COMMERCIAL)).andExpect(status().isForbidden());

        String email = UUID.randomUUID() + "@test.jobkibar";
        String candidate = read(register(email, ADMIN_PASSWORD).andExpect(status().isCreated()), "$.user.id");
        mvc.perform(json(post("/api/v1/auth/candidate/login"),
                "{\"email\": \"" + email + "\", \"password\": \"" + ADMIN_PASSWORD + "\"}"))
                .andExpect(status().isOk());
        call(get(AUDIT_LOG).param("actorId", candidate), bearer).andExpect(jsonPath("$.content", hasSize(0)));
    }

    private ResultActions log(String type) throws Exception {
        return call(get(AUDIT_LOG).param("type", type).param("actorId", actorId), bearer)
                .andExpect(status().isOk());
    }

    private static String source(String name, boolean collectionAuthorized) {
        return ("{\"name\": \"%s\", \"url\": \"https://exemple.test/journal\", \"collectionAuthorized\": %s,"
                + " \"active\": true}").formatted(name, collectionAuthorized);
    }
}
