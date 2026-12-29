package bf.jobkibar.recruitment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin ; les fichiers restent dans le serveur S3 jetable. */
@Transactional
class NoticeDocumentIT extends IntegrationTest {

    private static final String ADMIN = "/api/v1/admin/notices/";
    private static final String PUBLIC = "/api/v1/public/notices/";

    @Autowired
    private EntityManager entityManager;

    private String bearer;
    private String noticeId;

    @BeforeEach
    void prepare() throws Exception {
        bearer = bearerFor(Roles.ADMIN_RECRUITMENT);
        noticeId = insertNotice();
    }

    @Test
    @DisplayName("Joint, relu, publié : le visiteur reçoit exactement le fichier d'origine")
    void servesTheOriginalOncePublished() throws Exception {
        byte[] annex = pdf("annexe");
        byte[] original = pdf("avis");
        add("Pièce.pdf", annex, "PIECE_JOINTE", 0).andExpect(status().isCreated());
        String id = read(add("Avis d'infirmiers – été.pdf", original, "AVIS_ORIGINAL", 1)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("Avis d'infirmiers – été.pdf"))
                .andExpect(jsonPath("$.size").value(original.length)), "$.id");

        // L'avis d'origine passe avant les pièces jointes.
        call(get(ADMIN + noticeId + "/documents"), bearer)
                .andExpect(jsonPath("$[*].kind", contains("AVIS_ORIGINAL", "PIECE_JOINTE")));
        call(get(ADMIN + noticeId + "/history").param("sort", "createdAt,desc"), bearer)
                .andExpect(jsonPath("$.content[0].action").value("ADD_DOCUMENT"));
        assertThat(jdbc.queryForObject("select sha256 from notice_document where id = ?", String.class,
                UUID.fromString(id))).matches("[0-9a-f]{64}");

        // Rien n'est public avant la publication.
        mvc.perform(get(PUBLIC + noticeId + "/documents/" + id)).andExpect(status().isNotFound());
        setStatus("PUBLIE");
        mvc.perform(get(PUBLIC + noticeId))
                .andExpect(jsonPath("$.documents[0].id").value(id))
                .andExpect(jsonPath("$.documents[0].kind").value("AVIS_ORIGINAL"));
        mvc.perform(get(PUBLIC + noticeId + "/documents/" + id))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().longValue("Content-Length", original.length))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("%C3%A9t%C3%A9.pdf")))
                .andExpect(content().bytes(original));
        // Un document ne se lit pas par l'adresse d'un autre avis.
        String other = insertNotice();
        call(get(ADMIN + other + "/documents/" + id), bearer).andExpect(status().isNotFound());

        setStatus("SUSPENDU");
        mvc.perform(get(PUBLIC + noticeId + "/documents/" + id)).andExpect(status().isNotFound());
        call(get(ADMIN + noticeId + "/documents/" + id), bearer).andExpect(content().bytes(original));
    }

    @Test
    @DisplayName("Un document ajouté après la relecture empêche de valider l'ancienne version")
    void changesTheNoticeVersion() throws Exception {
        setStatus("A_VERIFIER");
        add("avis.pdf", pdf("avis"), "AVIS_ORIGINAL", 0).andExpect(status().isCreated());
        call(json(post(ADMIN + noticeId + "/transitions"), "{\"action\": \"VALIDATE\", \"version\": 0}"), bearer)
                .andExpect(status().isConflict());
        add("suite.pdf", pdf("suite"), "PIECE_JOINTE", 0).andExpect(status().isConflict());
        call(json(post(ADMIN + noticeId + "/transitions"), "{\"action\": \"VALIDATE\", \"version\": 1}"), bearer)
                .andExpect(status().isOk());
        flush();
        // Validé : ses documents ne changent plus.
        add("suite.pdf", pdf("suite"), "PIECE_JOINTE", 2).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Retiré, un document n'est plus servi, mais sa ligne est conservée et le fichier peut être rejoint")
    void removesWithoutErasing() throws Exception {
        String id = read(add("avis.pdf", pdf("avis"), "AVIS_ORIGINAL", 0), "$.id");
        add("copie.pdf", pdf("avis"), "PIECE_JOINTE", 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ce fichier est déjà joint à l'avis."));
        entityManager.clear();
        remove(id, 0).andExpect(status().isConflict());
        remove(id, version()).andExpect(status().isNoContent());
        flush();

        call(get(ADMIN + noticeId + "/documents"), bearer).andExpect(jsonPath("$", empty()));
        call(get(ADMIN + noticeId + "/documents/" + id), bearer).andExpect(status().isNotFound());
        remove(id, version()).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject(
                "select count(*) from notice_document where notice_id = ? and removed_by is not null", Integer.class,
                UUID.fromString(noticeId))).isEqualTo(1);
        add("avis.pdf", pdf("avis"), "AVIS_ORIGINAL", version()).andExpect(status().isCreated());
    }

    @Test
    void refusesWhatIsNotAReasonablePdf() throws Exception {
        add("avis.pdf", "<html>".getBytes(StandardCharsets.UTF_8), "AVIS_ORIGINAL", 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("file"))
                .andExpect(jsonPath("$.errors[0].code").value("NotPdf"));
        entityManager.clear();
        add("avis.pdf", new byte[0], "AVIS_ORIGINAL", version()).andExpect(status().isBadRequest());
        entityManager.clear();
        byte[] tooLarge = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy(pdf("x"), 0, tooLarge, 0, 5);
        add("avis.pdf", tooLarge, "AVIS_ORIGINAL", version()).andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));
        entityManager.clear();
        add("avis.pdf", pdf("x"), "INCONNU", version()).andExpect(status().isBadRequest());
        call(multipart(ADMIN + noticeId + "/documents").param("kind", "AVIS_ORIGINAL").param("version", "0"), bearer)
                .andExpect(status().isBadRequest());
    }

    @Test
    void acceptsFiveDocumentsAtMost() throws Exception {
        for (int index = 0; index < 5; index++) {
            add("piece.pdf", pdf("piece " + index), "PIECE_JOINTE", index).andExpect(status().isCreated());
        }
        add("piece.pdf", pdf("piece 6"), "PIECE_JOINTE", 5).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Un avis accepte 5 documents au plus."));
    }

    @Test
    void reservesManagementToRecruitment() throws Exception {
        String commercial = bearerFor(Roles.ADMIN_COMMERCIAL);
        call(get(ADMIN + noticeId + "/documents"), commercial).andExpect(status().isForbidden());
        call(delete(ADMIN + noticeId + "/documents/" + UUID.randomUUID()).param("version", "0"), commercial)
                .andExpect(status().isForbidden());
        assertUnauthenticated(mvc.perform(multipart(ADMIN + noticeId + "/documents")));
    }

    private ResultActions add(String name, byte[] content, String kind, long version) throws Exception {
        return call(multipart(ADMIN + noticeId + "/documents")
                .file(new MockMultipartFile("file", name, "application/octet-stream", content))
                .param("kind", kind).param("version", String.valueOf(version)), bearer);
    }

    private ResultActions remove(String id, long version) throws Exception {
        return call(delete(ADMIN + noticeId + "/documents/" + id).param("version", String.valueOf(version)), bearer);
    }

    /** Les erreurs n'annulent pas la transaction commune au test : la version peut avoir avancé quand même. */
    private long version() throws Exception {
        String body = call(get(ADMIN + noticeId), bearer).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.version").longValue();
    }

    private static byte[] pdf(String text) {
        return ("%PDF-1.4\n" + text + "\n%%EOF").getBytes(StandardCharsets.UTF_8);
    }

    private void setStatus(String status) {
        entityManager.flush();
        jdbc.update("""
                update recruitment_notice set status = ?, published_at = now(), validated_at = now(),
                    validated_by = (select id from app_user where account_type = 'ADMIN' limit 1) where id = ?
                """, status, UUID.fromString(noticeId));
        entityManager.clear();
    }

    private void flush() {
        entityManager.flush();
        entityManager.clear();
    }

    private String insertNotice() {
        UUID organization = jdbc.queryForObject(
                "insert into organization (name) values (?) returning id", UUID.class, "Organisme " + UUID.randomUUID());
        UUID source = jdbc.queryForObject("insert into source (name, url) values (?, ?) returning id",
                UUID.class, "Source " + UUID.randomUUID(), "https://exemple.test/" + UUID.randomUUID());
        return jdbc.queryForObject("""
                insert into recruitment_notice (status, title, description, language, organization_id, country_id,
                    category_id, source_id, source_url, publication_date)
                select 'BROUILLON', 'Avis avec PDF', 'Texte', 'FR', ?, (select id from country where code = 'BF'),
                    (select id from category where code = 'SANTE_SOCIAL'), ?, 'https://exemple.test/avis/1',
                    current_date - 5
                returning id
                """, UUID.class, organization, source).toString();
    }
}
