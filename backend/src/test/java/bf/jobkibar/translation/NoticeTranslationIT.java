package bf.jobkibar.translation;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Chaque test est annulé à la fin : les requêtes MockMvc partagent sa transaction. */
@Transactional
class NoticeTranslationIT extends IntegrationTest {

    private static final String PUBLIC = "/api/v1/public/notices";

    @Autowired
    private EntityManager entityManager;
    @Autowired
    private ObjectMapper mapper;

    private String bearer;
    private String noticeId;
    private UUID organizationId;

    @BeforeEach
    void prepare() throws Exception {
        bearer = bearerFor(Roles.ADMIN_RECRUITMENT);
        organizationId = jdbc.queryForObject("insert into organization (name) values (?) returning id",
                UUID.class, "Organisme " + UUID.randomUUID());
        noticeId = insertNotice("PUBLIE", "FR");
    }

    @Test
    @DisplayName("Une traduction n'est publique qu'une fois relue ; l'original et son statut ne changent pas")
    void showsTranslationOnceVerified() throws Exception {
        read().andExpect(jsonPath("$.state").value("ABSENTE"))
                .andExpect(jsonPath("$.editable").value(true))
                .andExpect(jsonPath("$.language").value("EN"))
                .andExpect(jsonPath("$.version").isEmpty());

        save("Nurse", "Dressing wounds", false).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("A_VERIFIER"))
                .andExpect(jsonPath("$.verifiedByName").isEmpty());
        publicNotice().andExpect(jsonPath("$.translation").isEmpty());
        assertSearch("wounds", 0);

        save("Nurse", " <b>Dressing</b> wounds\n", true).andExpect(jsonPath("$.state").value("VERIFIEE"))
                .andExpect(jsonPath("$.verifiedByName").value("Compte de test"));
        publicNotice().andExpect(jsonPath("$.title").value("Infirmière à l'hôpital"))
                .andExpect(jsonPath("$.description").value("Soigner\nles blessés"))
                .andExpect(jsonPath("$.language").value("FR"))
                .andExpect(jsonPath("$.translation.language").value("EN"))
                .andExpect(jsonPath("$.translation.title").value("Nurse"))
                .andExpect(jsonPath("$.translation.description").value("<b>Dressing</b> wounds"))
                .andExpect(jsonPath("$.translation.verifiedByName").doesNotExist());
        assertSearch("WOUNDS", 1).andExpect(jsonPath("$.content[0].translation.title").value("Nurse"))
                .andExpect(jsonPath("$.content[0].title").value("Infirmière à l'hôpital"));
        // Les mots peuvent venir des deux textes.
        assertSearch("wounds infirmiere", 1);

        call(get("/api/v1/admin/notices/" + noticeId + "/history"), bearer)
                .andExpect(jsonPath("$.content[*].action", contains("TRANSLATE", "VERIFY_TRANSLATION")))
                .andExpect(jsonPath("$.content[1].toStatus").value("PUBLIE"))
                .andExpect(jsonPath("$.content[1].actorName").value("Compte de test"));
    }

    @Test
    @DisplayName("Un texte retouché sans nouvelle relecture n'est plus public")
    void editingRemovesVerification() throws Exception {
        save("Nurse", "Text", true);
        save("Nurses", "Text", false).andExpect(jsonPath("$.state").value("A_VERIFIER"))
                .andExpect(jsonPath("$.verifiedAt").isEmpty());
        publicNotice().andExpect(jsonPath("$.translation").isEmpty());
    }

    @Test
    @DisplayName("Dès que l'original change, la traduction n'est plus servie, jusqu'à une nouvelle relecture")
    void originalChangeOutdatesTranslation() throws Exception {
        save("Nurse", "Dressing wounds", true);
        String readBefore = read(read(), "$.originalFingerprint");
        jdbc.update("update recruitment_notice set description = 'Autre texte' where id = ?",
                UUID.fromString(noticeId));
        flush();

        read().andExpect(jsonPath("$.state").value("PERIMEE")).andExpect(jsonPath("$.title").value("Nurse"));
        publicNotice().andExpect(jsonPath("$.translation").isEmpty());
        assertSearch("wounds", 0);

        Map<String, Object> request = request("Nurse", "Other text", true);
        request.put("originalFingerprint", readBefore);
        send(request).andExpect(status().isConflict());
        save("Nurse", "Other text", true).andExpect(jsonPath("$.state").value("VERIFIEE"));
        publicNotice().andExpect(jsonPath("$.translation.description").value("Other text"));
    }

    @Test
    @DisplayName("Un avis en anglais se traduit en français ; corriger sa langue périme la traduction")
    void followsOriginalLanguage() throws Exception {
        noticeId = insertNotice("PUBLIE", "EN");
        save("Infirmier", "Texte", true).andExpect(jsonPath("$.language").value("FR"));
        jdbc.update("update recruitment_notice set language = 'FR' where id = ?", UUID.fromString(noticeId));
        flush();
        read().andExpect(jsonPath("$.state").value("PERIMEE")).andExpect(jsonPath("$.language").value("EN"));
        save("Nurse", "Text", true);
        publicNotice().andExpect(jsonPath("$.translation.language").value("EN"));
    }

    @Test
    void rejectsStaleVersion() throws Exception {
        Map<String, Object> first = request("Nurse", "Text", false);
        send(first).andExpect(status().isOk());
        flush();
        send(first).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void validatesText() throws Exception {
        save(" ", "Text", true).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("title"));
        save("Nurse", "", true).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("description"));
        save("x".repeat(301), "Text", true).andExpect(status().isBadRequest());
        Map<String, Object> request = request("Nurse", "Text", true);
        request.remove("verified");
        send(request).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("verified"));
    }

    @Test
    @DisplayName("Un avis archivé ou sans texte ne se traduit pas ; un avis inconnu répond 404")
    void refusesUntranslatableNotices() throws Exception {
        noticeId = insertNotice("ARCHIVE", "FR");
        read().andExpect(jsonPath("$.editable").value(false));
        save("Nurse", "Text", true).andExpect(status().isConflict());

        noticeId = jdbc.queryForObject(
                "insert into recruitment_notice (status, title) values ('BROUILLON', 'Sans texte') returning id",
                UUID.class).toString();
        read().andExpect(jsonPath("$.editable").value(false)).andExpect(jsonPath("$.language").isEmpty());
        Map<String, Object> request = request("Nurse", "Text", true);
        request.put("originalFingerprint", "x");
        send(request).andExpect(status().isConflict());

        noticeId = UUID.randomUUID().toString();
        call(get(url()), bearer).andExpect(status().isNotFound());
    }

    @Test
    void onlyRecruitmentAdminsTranslate() throws Exception {
        assertUnauthenticated(mvc.perform(get(url())));
        String commercial = bearerFor(Roles.ADMIN_COMMERCIAL);
        call(get(url()), commercial).andExpect(status().isForbidden());
        call(json(put(url()), mapper.writeValueAsString(request("Nurse", "Text", true))), commercial)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("La base refuse une relecture sans auteur")
    void databaseRequiresVerifier() {
        assertThatThrownBy(() -> jdbc.update("""
                insert into notice_translation (notice_id, language, title, description, original_fingerprint, verified_at)
                values (?, 'EN', 'Nurse', 'Text', 'x', now())""", UUID.fromString(noticeId)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_notice_translation_verified");
    }

    private String url() {
        return "/api/v1/admin/notices/" + noticeId + "/translation";
    }

    private ResultActions read() throws Exception {
        return call(get(url()), bearer).andExpect(status().isOk());
    }

    /** Enregistre à partir de ce que l'administrateur vient de lire. */
    private ResultActions save(String title, String description, boolean verified) throws Exception {
        return send(request(title, description, verified));
    }

    private Map<String, Object> request(String title, String description, boolean verified) throws Exception {
        Map<String, Object> request = new HashMap<>();
        request.put("title", title);
        request.put("description", description);
        request.put("verified", verified);
        String current = read().andReturn().getResponse().getContentAsString();
        request.put("originalFingerprint", JsonPath.<Object>read(current, "$.originalFingerprint"));
        request.put("version", JsonPath.<Object>read(current, "$.version"));
        return request;
    }

    private ResultActions send(Map<String, Object> request) throws Exception {
        ResultActions result = call(json(put(url()), mapper.writeValueAsString(request)), bearer);
        flush();
        return result;
    }

    private ResultActions publicNotice() throws Exception {
        return mvc.perform(get(PUBLIC + "/" + noticeId)).andExpect(status().isOk());
    }

    private ResultActions assertSearch(String words, int count) throws Exception {
        return mvc.perform(get(PUBLIC).param("q", words).param("organizationId", organizationId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(count)));
    }

    private String insertNotice(String status, String language) {
        UUID source = jdbc.queryForObject("insert into source (name, url) values (?, ?) returning id",
                UUID.class, "Source " + UUID.randomUUID(), "https://exemple.test/" + UUID.randomUUID());
        return jdbc.queryForObject("""
                insert into recruitment_notice (status, title, description, language, organization_id, country_id,
                    category_id, source_id, source_url, publication_date, validated_by, validated_at, published_at)
                select ?, 'Infirmière à l''hôpital', E'Soigner\\nles blessés', ?, ?,
                    (select id from country where code = 'BF'),
                    (select id from category where code = 'SANTE_SOCIAL'), ?, 'https://exemple.test/avis/1',
                    current_date - 5, (select id from app_user where account_type = 'ADMIN' limit 1), now(), now()
                returning id
                """, UUID.class, status, language, organizationId, source).toString();
    }

    /** Simule des requêtes indépendantes : la prochaine lecture vient de la base. */
    private void flush() {
        entityManager.flush();
        entityManager.clear();
    }
}
