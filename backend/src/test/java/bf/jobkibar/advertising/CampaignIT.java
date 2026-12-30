package bf.jobkibar.advertising;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin ; les images restent dans le serveur S3 jetable. */
@Transactional
class CampaignIT extends IntegrationTest {

    private static final String ADVERTISERS = "/api/v1/admin/advertisers";
    private static final String CAMPAIGNS = "/api/v1/admin/campaigns";
    private static final String PUBLIC = "/api/v1/public/campaigns";
    private static final String CANDIDATE = "/api/v1/candidate/campaigns";

    private final LocalDate today = LocalDate.now(ZoneOffset.UTC);

    @Autowired
    private EntityManager entityManager;

    private String bearer;
    private String advertiserId;

    @BeforeEach
    void prepare() throws Exception {
        bearer = bearerFor(Roles.ADMIN_COMMERCIAL);
        advertiserId = read(call(json(post(ADVERTISERS),
                "{\"name\": \"École Exemple\", \"contactName\": \"Awa\", \"contactPhone\": \"+226 70 00 00 00\"}"), bearer)
                .andExpect(status().isCreated()), "$.id");
    }

    @Test
    @DisplayName("Un brouillon n'est pas public ; diffusé puis suspendu, il apparaît puis disparaît aussitôt")
    void servesOnlyWhatIsActive() throws Exception {
        String id = create(body("LISTE", "\"BF\", \"ML\"", today, today.plusDays(10)));
        call(get(CAMPAIGNS + "/" + id), bearer)
                .andExpect(jsonPath("$.state").value("BROUILLON"))
                .andExpect(jsonPath("$.countries", contains("BF", "ML")));
        shown("LISTE", "BF").andExpect(jsonPath("$.campaigns", empty()));

        activate(id, true).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("EN_COURS"));
        shown("LISTE", "BF")
                .andExpect(jsonPath("$.campaigns[0].id").value(id))
                .andExpect(jsonPath("$.campaigns[0].advertiserName").value("École Exemple"))
                .andExpect(jsonPath("$.campaigns[0].titleFr").value("Formation comptable"))
                // Rien de commercial ni de personnel n'est public.
                .andExpect(jsonPath("$.campaigns[0].name").doesNotExist())
                .andExpect(jsonPath("$.campaigns[0].price").doesNotExist())
                .andExpect(content().string(not(containsString("70 00 00"))));
        activate(id, true).andExpect(status().isConflict());

        activate(id, false).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("SUSPENDUE"));
        shown("LISTE", "BF").andExpect(jsonPath("$.campaigns", empty()));
        activate(id, false).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Emplacement, pays et période choisissent les campagnes")
    void targets() throws Exception {
        String burkina = running("LISTE", "\"BF\"", today, today);
        String all = running("LISTE", "\"BF\", \"ML\", \"NE\"", today.minusDays(3), today.plusDays(3));
        String detail = running("FICHE", "\"BF\"", today, today.plusDays(1));
        running("LISTE", "\"BF\"", today.plusDays(1), today.plusDays(2));

        shown("LISTE", "BF").andExpect(jsonPath("$.campaigns[*].id", containsInAnyOrder(burkina, all)));
        shown("LISTE", "ML").andExpect(jsonPath("$.campaigns[*].id", contains(all)));
        mvc.perform(get(PUBLIC).param("placement", "LISTE").param("country", "ML", "NE"))
                .andExpect(jsonPath("$.campaigns[*].id", contains(all)));
        mvc.perform(get(PUBLIC).param("placement", "LISTE"))
                .andExpect(jsonPath("$.campaigns[*].id", containsInAnyOrder(burkina, all)));
        shown("FICHE", "BF").andExpect(jsonPath("$.campaigns[*].id", contains(detail)));
        shown("FICHE", "XX").andExpect(jsonPath("$.campaigns", empty()));
        mvc.perform(get(PUBLIC).param("placement", "AILLEURS")).andExpect(status().isBadRequest());

        for (int index = 0; index < 5; index++) {
            running("FICHE", "\"BF\"", today, today);
        }
        shown("FICHE", "BF").andExpect(jsonPath("$.campaigns", hasSize(5)));
    }

    @Test
    @DisplayName("Un abonné Premium ne reçoit aucune publicité ; un autre candidat, si")
    void sparesPremiumMembers() throws Exception {
        String id = running("LISTE", "\"BF\"", today, today);
        String email = UUID.randomUUID() + "@test.jobkibar";
        String candidate = "Bearer "
                + read(register(email, ADMIN_PASSWORD).andExpect(status().isCreated()), "$.accessToken");
        call(get(CANDIDATE).param("placement", "LISTE"), candidate)
                .andExpect(status().isOk()).andExpect(jsonPath("$.campaigns[*].id", contains(id)));

        entityManager.flush();
        makePremium(email);
        call(get(CANDIDATE).param("placement", "LISTE"), candidate)
                .andExpect(status().isOk()).andExpect(jsonPath("$.campaigns", empty()))
                .andExpect(jsonPath("$.networkAds").value(false));

        assertUnauthenticated(mvc.perform(get(CANDIDATE).param("placement", "LISTE")));
        call(get(CANDIDATE).param("placement", "LISTE"), bearer).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Affichages et clics s'additionnent par jour, seulement pendant la diffusion")
    void countsViewsAndClicks() throws Exception {
        String id = running("LISTE", "\"BF\"", today.minusDays(1), today.plusDays(1));
        entityManager.flush();
        jdbc.update("insert into campaign_daily_stat values (?, ?, 40, 3)", UUID.fromString(id), today.minusDays(1));
        for (int index = 0; index < 3; index++) {
            mvc.perform(post(PUBLIC + "/" + id + "/views")).andExpect(status().isNoContent());
        }
        mvc.perform(post(PUBLIC + "/" + id + "/clicks")).andExpect(status().isNoContent());

        call(get(CAMPAIGNS + "/" + id), bearer)
                .andExpect(jsonPath("$.views").value(43)).andExpect(jsonPath("$.clicks").value(4));
        call(get(CAMPAIGNS).param("state", "EN_COURS"), bearer)
                .andExpect(jsonPath("$.content[0].views").value(43));
        call(get(CAMPAIGNS + "/" + id + "/days"), bearer)
                .andExpect(jsonPath("$[*].day", contains(today.toString(), today.minusDays(1).toString())))
                .andExpect(jsonPath("$[*].views", contains(3, 40)))
                .andExpect(jsonPath("$[*].clicks", contains(1, 3)));

        activate(id, false).andExpect(status().isOk());
        mvc.perform(post(PUBLIC + "/" + id + "/views")).andExpect(status().isNotFound());
        mvc.perform(post(PUBLIC + "/" + UUID.randomUUID() + "/clicks")).andExpect(status().isNotFound());
        call(get(CAMPAIGNS + "/" + id), bearer).andExpect(jsonPath("$.views").value(43));
    }

    @Test
    @DisplayName("L'image est servie telle quelle pendant la diffusion ; remplacée, son adresse change")
    void servesTheImage() throws Exception {
        String id = running("LISTE", "\"BF\"", today, today);
        byte[] banner = image("png", 1200, 600);
        String first = read(upload(id, banner).andExpect(status().isOk())
                .andExpect(jsonPath("$.image.width").value(1200))
                .andExpect(jsonPath("$.image.size").value(banner.length)), "$.image.id");
        String path = PUBLIC + "/" + id + "/images/";
        mvc.perform(get(path + first)).andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(banner))
                .andExpect(header().string("Cache-Control", containsString("max-age=2592000")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        call(get(CAMPAIGNS + "/" + id + "/image"), bearer).andExpect(content().bytes(banner));

        byte[] replacement = image("jpg", 900, 300);
        String second = read(upload(id, replacement).andExpect(status().isOk()), "$.image.id");
        mvc.perform(get(path + first)).andExpect(status().isNotFound());
        mvc.perform(get(path + second)).andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(replacement));

        activate(id, false).andExpect(status().isOk());
        mvc.perform(get(path + second)).andExpect(status().isNotFound());
        call(delete(CAMPAIGNS + "/" + id + "/image").param("version", version(id)), bearer)
                .andExpect(status().isOk()).andExpect(jsonPath("$.image").value(nullValue()));
        entityManager.flush();
        call(get(CAMPAIGNS + "/" + id + "/image"), bearer).andExpect(status().isNotFound());
    }

    @Test
    void refusesUnsuitableImages() throws Exception {
        String id = create(body("LISTE", "\"BF\"", today, today));
        assertRefusedImage(id, new byte[0], "Empty");
        assertRefusedImage(id, "<svg onload='alert(1)'/>".getBytes(StandardCharsets.UTF_8), "NotImage");
        assertRefusedImage(id, image("gif", 1200, 600), "NotImage");
        assertRefusedImage(id, Arrays.copyOf(image("png", 1200, 600), 20), "NotImage");
        assertRefusedImage(id, image("png", 400, 200), "Dimensions");
        assertRefusedImage(id, image("png", 800, 800), "Dimensions");
        assertRefusedImage(id, image("png", 2000, 400), "Dimensions");
        assertRefusedImage(id, Arrays.copyOf(image("png", 1200, 600), 500 * 1024 + 1), "TooLarge");
    }

    @Test
    @DisplayName("Une saisie incohérente est refusée, champ par champ")
    void validates() throws Exception {
        String valid = body("LISTE", "\"BF\"", today, today);
        refused(body("LISTE", "\"BF\"", today, today.minusDays(1)), "endDate");
        refused(body("LISTE", "\"BF\"", today, today.plusDays(366)), "endDate");
        refused(body("LISTE", "", today, today), "countries");
        refused(body("LISTE", "\"XX\"", today, today), "countries");
        refused(valid.replace("\"titleEn\": null", "\"titleEn\": \"Accounting\""), "textEn");
        refused(valid.replace("https://exemple.test/", "javascript:alert(1)"), "targetUrl");
        refused(valid.replace("250000", "0.5"), "price");
        refused(valid.replace(advertiserId, UUID.randomUUID().toString()), "advertiserId");
        create(body("LISTE", "\"BF\"", today, today.plusDays(365)));
    }

    @Test
    @DisplayName("Une campagne finie ne se relance qu'avec une nouvelle période")
    void requiresAPeriodToCome() throws Exception {
        String id = create(body("LISTE", "\"BF\"", today.minusDays(5), today.minusDays(1)));
        activate(id, true).andExpect(status().isConflict());
        update(id, version(id), body("LISTE", "\"BF\"", today.minusDays(5), today)).andExpect(status().isOk());
        activate(id, true).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Une modification faite sur une version périmée est refusée")
    void refusesStaleChanges() throws Exception {
        String id = create(body("LISTE", "\"BF\"", today, today));
        String stale = version(id);
        // Changer les seuls pays crée aussi une nouvelle version.
        update(id, stale, body("LISTE", "\"BF\", \"NE\"", today, today)).andExpect(status().isOk());
        assertThat(version(id)).isNotEqualTo(stale);
        update(id, stale, body("LISTE", "\"ML\"", today, today)).andExpect(status().isConflict());
        call(json(post(CAMPAIGNS + "/" + id + "/activation"), "{\"active\": true, \"version\": " + stale + "}"), bearer)
                .andExpect(status().isConflict());
        call(json(put(CAMPAIGNS + "/" + id), body("LISTE", "\"ML\"", today, today)), bearer)
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Les états affichés et les filtres suivent la même règle")
    void filtersByState() throws Exception {
        String draft = create(body("LISTE", "\"BF\"", today, today));
        String planned = running("LISTE", "\"BF\"", today.plusDays(2), today.plusDays(3));
        String current = running("LISTE", "\"BF\"", today, today);
        String suspended = running("LISTE", "\"BF\"", today, today);
        activate(suspended, false).andExpect(status().isOk());
        String ended = running("LISTE", "\"BF\"", today, today);
        update(ended, version(ended), body("LISTE", "\"BF\"", today.minusDays(9), today.minusDays(1)))
                .andExpect(status().isOk());

        assertOnlyInState("BROUILLON", draft);
        assertOnlyInState("PROGRAMMEE", planned);
        assertOnlyInState("EN_COURS", current);
        assertOnlyInState("SUSPENDUE", suspended);
        assertOnlyInState("TERMINEE", ended);
        call(get(CAMPAIGNS).param("advertiserId", UUID.randomUUID().toString()), bearer)
                .andExpect(jsonPath("$.content", empty()));
        call(get(CAMPAIGNS).param("sort", "price"), bearer).andExpect(status().isBadRequest());
    }

    @Test
    void managesAdvertisers() throws Exception {
        call(json(post(ADVERTISERS), "{\"name\": \" école exemple \"}"), bearer).andExpect(status().isConflict());
        call(json(post(ADVERTISERS), "{\"name\": \"X\", \"contactEmail\": \"faux\"}"), bearer)
                .andExpect(status().isBadRequest());
        call(json(put(ADVERTISERS + "/" + advertiserId), "{\"name\": \"École Exemple\", \"contactName\": \" \"}"), bearer)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactName").value(nullValue()));
        call(json(put(ADVERTISERS + "/" + advertiserId),
                "{\"name\": \"École Exemple\", \"kind\": \"INSTITUTION\", \"countryCode\": \"ML\"}"), bearer)
                .andExpect(status().isOk());
        call(json(put(ADVERTISERS + "/" + advertiserId), "{\"name\": \"École Exemple\", \"countryCode\": \"ZZ\"}"), bearer)
                .andExpect(status().isBadRequest());
        create(body("LISTE", "\"BF\"", today, today));
        running("LISTE", "\"BF\"", today, today);
        call(get(ADVERTISERS).param("q", "exemple"), bearer)
                .andExpect(jsonPath("$.content[*].id", contains(advertiserId)))
                .andExpect(jsonPath("$.content[0].kind").value("INSTITUTION"))
                .andExpect(jsonPath("$.content[0].countryCode").value("ML"))
                .andExpect(jsonPath("$.content[0].campaigns").value(2))
                .andExpect(jsonPath("$.content[0].running").value(1));
    }

    @Test
    @DisplayName("Le journal garde la trace des changements ; le recrutement n'accède pas à la publicité")
    void auditsAndProtects() throws Exception {
        String id = running("LISTE", "\"BF\"", today, today);
        upload(id, image("png", 1200, 600)).andExpect(status().isOk());
        call(get("/api/v1/admin/audit-log").param("type", "CAMPAIGN", "ADVERTISER"), bearerFor(Roles.SUPER_ADMIN))
                .andExpect(jsonPath("$.content[*].action", hasItem("START_CAMPAIGN")))
                .andExpect(jsonPath("$.content[*].action", hasItem("SET_IMAGE")))
                .andExpect(jsonPath("$.content[?(@.action == 'CREATE' && @.subjectType == 'CAMPAIGN')].detail",
                        hasItem(containsString("Montant (FCFA) : 250000"))));

        String recruitment = bearerFor(Roles.ADMIN_RECRUITMENT);
        call(get(CAMPAIGNS), recruitment).andExpect(status().isForbidden());
        call(get(ADVERTISERS), recruitment).andExpect(status().isForbidden());
        call(get(CAMPAIGNS + "/" + id + "/image"), recruitment).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("La base refuse elle-même une campagne incohérente")
    void enforcesConstraints() throws Exception {
        create(body("LISTE", "\"BF\"", today, today));
        entityManager.flush();
        assertThatThrownBy(() -> jdbc.update("update campaign set title_en = 'x'"))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_campaign_english");
    }

    private void assertOnlyInState(String state, String id) throws Exception {
        call(get(CAMPAIGNS).param("state", state).param("advertiserId", advertiserId), bearer)
                .andExpect(jsonPath("$.content[*].id", contains(id)))
                .andExpect(jsonPath("$.content[0].state").value(state));
    }

    private void refused(String body, String field) throws Exception {
        call(json(post(CAMPAIGNS), body), bearer).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value(field));
    }

    private void assertRefusedImage(String id, byte[] content, String code) throws Exception {
        upload(id, content).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("file"))
                .andExpect(jsonPath("$.errors[0].code").value(code));
    }

    private ResultActions shown(String placement, String country) throws Exception {
        return mvc.perform(get(PUBLIC).param("placement", placement).param("country", country))
                .andExpect(status().isOk());
    }

    private String running(String placement, String countries, LocalDate start, LocalDate end) throws Exception {
        String id = create(body(placement, countries, start, end));
        activate(id, true).andExpect(status().isOk());
        return id;
    }

    private String create(String body) throws Exception {
        return read(call(json(post(CAMPAIGNS), body), bearer).andExpect(status().isCreated()), "$.id");
    }

    private ResultActions update(String id, String version, String body) throws Exception {
        return call(json(put(CAMPAIGNS + "/" + id), body.replace("\"version\": null", "\"version\": " + version)),
                bearer);
    }

    private ResultActions activate(String id, boolean active) throws Exception {
        return call(json(post(CAMPAIGNS + "/" + id + "/activation"),
                "{\"active\": " + active + ", \"version\": " + version(id) + "}"), bearer);
    }

    private ResultActions upload(String id, byte[] content) throws Exception {
        return call(multipart(CAMPAIGNS + "/" + id + "/image")
                .file(new MockMultipartFile("file", "image.png", "image/png", content))
                .param("version", version(id)), bearer);
    }

    private String version(String id) throws Exception {
        String body = call(get(CAMPAIGNS + "/" + id), bearer).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.version").toString();
    }

    private String body(String placement, String countries, LocalDate start, LocalDate end) {
        return """
                {"advertiserId": "%s", "name": "Rentrée", "placement": "%s", "countries": [%s],
                 "startDate": "%s", "endDate": "%s", "titleFr": "Formation comptable",
                 "textFr": "Inscriptions ouvertes.", "titleEn": null, "textEn": null,
                 "targetUrl": "https://exemple.test/", "price": 250000, "version": null}
                """.formatted(advertiserId, placement, countries, start, end);
    }

    private static byte[] image(String format, int width, int height) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, output);
        return output.toByteArray();
    }
}
