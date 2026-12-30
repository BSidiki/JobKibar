package bf.jobkibar.moderation;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin : les requêtes MockMvc partagent sa transaction. */
@Transactional
class NoticeReportIT extends IntegrationTest {

    private static final String ADMIN = "/api/v1/admin/reports";

    /** Une adresse par test : la limite par adresse survit à l'annulation de la transaction. */
    private static final AtomicInteger ADDRESSES = new AtomicInteger();

    @Autowired
    private EntityManager entityManager;

    private final String address = "198.51.100." + ADDRESSES.incrementAndGet();
    private String bearer;
    private String noticeId;

    @BeforeEach
    void prepare() throws Exception {
        bearer = bearerFor(Roles.ADMIN_RECRUITMENT);
        noticeId = insertNotice("Avis signalé", "PUBLIE", "null");
    }

    @Test
    @DisplayName("Un visiteur signale sans compte ; l'administrateur lit puis traite, une seule fois")
    void reportsThenHandles() throws Exception {
        report(noticeId, "DATE_LIMITE", null).andExpect(status().isNoContent());
        report(noticeId, "AUTRE", "  <b>Le lieu</b>\\u0000 est faux ").andExpect(status().isNoContent());
        flush();

        List<String> ids = JsonPath.read(call(get(ADMIN).param("noticeId", noticeId).param("status", "A_TRAITER"),
                bearer)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].reason", containsInAnyOrder("DATE_LIMITE", "AUTRE")))
                .andExpect(jsonPath("$.content[?(@.reason == 'AUTRE')].message", contains("<b>Le lieu</b> est faux")))
                .andExpect(jsonPath("$.content[0].noticeTitle").value("Avis signalé"))
                .andExpect(jsonPath("$.content[0].noticeStatus").value("PUBLIE"))
                .andExpect(jsonPath("$.content[0].handledByName").isEmpty())
                .andReturn().getResponse().getContentAsString(), "$.content[*].id");

        handle("CORRIGE", ids.get(0)).andExpect(status().isNoContent());
        flush();
        // L'un des deux est déjà traité : l'autre reste à traiter.
        handle("SANS_SUITE", ids.get(0), ids.get(1)).andExpect(status().isConflict());
        flush();

        call(get(ADMIN).param("noticeId", noticeId).param("status", "CORRIGE"), bearer)
                .andExpect(jsonPath("$.content[*].id", contains(ids.get(0))))
                .andExpect(jsonPath("$.content[0].comment").value("Vérifié"))
                .andExpect(jsonPath("$.content[0].handledByName").value("Compte de test"))
                .andExpect(jsonPath("$.content[0].handledAt").isNotEmpty());
        call(get(ADMIN).param("noticeId", noticeId).param("status", "A_TRAITER"), bearer)
                .andExpect(jsonPath("$.content[*].id", contains(ids.get(1))));
        // Un signalement ne retire jamais l'avis de lui-même.
        mvc.perform(get("/api/v1/public/notices/" + noticeId)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Les signalements se cherchent par titre d'avis ou message, et se comptent par état")
    void searchesAndCounts() throws Exception {
        String title = "Concours des douanes " + noticeId;
        String other = insertNotice(title, "PUBLIE", "null");
        report(other, "LIEN", null).andExpect(status().isNoContent());
        report(noticeId, "AUTRE", "Vu à Dori").andExpect(status().isNoContent());
        flush();
        call(get(ADMIN).param("q", title.toUpperCase()), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].noticeId", contains(other)));
        call(get(ADMIN).param("q", "à dori"), bearer)
                .andExpect(jsonPath("$.content[*].noticeId", contains(noticeId)));
        call(get(ADMIN).param("q", "100%"), bearer).andExpect(jsonPath("$.content.length()").value(0));
        int pending = jdbc.queryForObject("select count(*) from notice_report where status = 'A_TRAITER'", Integer.class);
        call(get(ADMIN + "/counts"), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.A_TRAITER").value(pending))
                .andExpect(jsonPath("$.SANS_SUITE").isNumber());
    }

    @Test
    @DisplayName("Un avis qui n'est pas visible du public ne peut pas être signalé")
    void refusesHiddenNotices() throws Exception {
        report(insertNotice("Avis signalé", "SUSPENDU", "null"), "LIEN", null).andExpect(status().isNotFound());
        report(insertNotice("Avis signalé", "PUBLIE", "current_date - 2"), "LIEN", null).andExpect(status().isNotFound());
        report(UUID.randomUUID().toString(), "LIEN", null).andExpect(status().isNotFound());
    }

    @Test
    void validatesReport() throws Exception {
        report(noticeId, "AUTRE", "   ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("message"));
        report(noticeId, "CONTENU", "x".repeat(1001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("message"));
        report(noticeId, "INCONNU", null).andExpect(status().isBadRequest());
        submit(noticeId, "{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("reason"));
        call(get(ADMIN).param("noticeId", noticeId), bearer).andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void validatesHandling() throws Exception {
        handle("CORRIGE", UUID.randomUUID().toString()).andExpect(status().isNotFound());
        handle("CORRIGE").andExpect(status().isBadRequest());
        handle("A_TRAITER", UUID.randomUUID().toString()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("outcome"));
    }

    @Test
    @DisplayName("Un avis déjà beaucoup signalé n'accepte plus de signalement tant qu'ils ne sont pas traités")
    void capsPendingReportsPerNotice() throws Exception {
        jdbc.update("insert into notice_report (notice_id, reason) select ?, 'LIEN' from generate_series(1, 20)",
                UUID.fromString(noticeId));
        report(noticeId, "LIEN", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
        report(insertNotice("Avis signalé", "PUBLIE", "null"), "LIEN", null).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Trop de signalements depuis une même adresse : refus avec le délai d'attente")
    void limitsReportsPerAddress() throws Exception {
        for (int i = 0; i < 20; i++) {
            report(UUID.randomUUID().toString(), "LIEN", null).andExpect(status().isNotFound());
        }
        report(noticeId, "LIEN", null).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("Seuls les administrateurs du recrutement lisent et traitent les signalements")
    void restrictsAdministration() throws Exception {
        assertUnauthenticated(mvc.perform(json(post(ADMIN + "/handling"), "{}")));
        String commercial = bearerFor(Roles.ADMIN_COMMERCIAL);
        call(get(ADMIN), commercial).andExpect(status().isForbidden());
        call(json(post(ADMIN + "/handling"),
                "{\"ids\": [\"" + UUID.randomUUID() + "\"], \"outcome\": \"CORRIGE\"}"), commercial)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("La base refuse un signalement traité sans auteur")
    void databaseRequiresHandler() {
        assertThatThrownBy(() -> jdbc.update(
                "insert into notice_report (notice_id, reason, status) values (?, 'LIEN', 'CORRIGE')",
                UUID.fromString(noticeId)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_notice_report_handled");
    }

    private ResultActions report(String notice, String reason, String message) throws Exception {
        return submit(notice, "{\"reason\": \"" + reason + "\", \"message\": "
                + (message == null ? "null" : "\"" + message + "\"") + "}");
    }

    private ResultActions submit(String notice, String body) throws Exception {
        return mvc.perform(json(post("/api/v1/public/notices/" + notice + "/reports"), body).with(request -> {
            request.setRemoteAddr(address);
            return request;
        }));
    }

    private ResultActions handle(String outcome, String... ids) throws Exception {
        String list = ids.length == 0 ? "" : "\"" + String.join("\", \"", ids) + "\"";
        return call(json(post(ADMIN + "/handling"),
                "{\"ids\": [" + list + "], \"outcome\": \"" + outcome + "\", \"comment\": \" Vérifié \"}"), bearer);
    }

    /** Simule des requêtes indépendantes : la prochaine lecture vient de la base. */
    private void flush() {
        entityManager.flush();
        entityManager.clear();
    }
}
