package bf.jobkibar.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

/** Chaque test est annulé à la fin. Les autres classes laissent des données : seuls les écarts sont vérifiés. */
@Transactional
class CollectionReportIT extends IntegrationTest {

    private static final String OVERVIEW = "/api/v1/admin/collection";

    private String bearer;

    @BeforeEach
    void signIn() throws Exception {
        bearer = bearerFor(Roles.ADMIN_RECRUITMENT);
    }

    @Test
    @DisplayName("Les avis collectés se comptent par étape de revue, sans ceux saisis à la main")
    void countsCollectedByStage() throws Exception {
        String before = body(OVERVIEW);
        collect(insertNotice("Complet", "BROUILLON", "null"), 0);
        String incomplete = insertNotice("Incomplet", "BROUILLON", "null");
        jdbc.update("update recruitment_notice set category_id = null where id = ?::uuid", incomplete);
        collect(incomplete, 0);
        collect(insertNotice("En validation", "A_VERIFIER", "null"), 40);
        collect(insertNotice("Validé", "VALIDE", "null"), 0);
        collect(insertNotice("Rejeté", "REJETE", "null"), 0);
        insertNotice("Saisi à la main", "BROUILLON", "null");

        String after = body(OVERVIEW);
        assertThat(growth(before, after, "$.collected.detected")).isEqualTo(5);
        assertThat(growth(before, after, "$.collected.today")).isEqualTo(4);
        for (String stage : List.of("toComplete", "toReview", "inReview", "ready", "setAside")) {
            assertThat(growth(before, after, "$.collected." + stage)).as(stage).isEqualTo(1);
        }
        assertThat(growth(before, after, "$.collectedByMonth[5].count")).isEqualTo(4);
        assertThat(growth(before, after, "$.sources.total")).isEqualTo(6);
        assertThat(growth(before, after, "$.sourceStates.unauthorized")).isEqualTo(6);
        assertThat(growth(before, after, "$.duplicates")).isPositive();
        assertThat(JsonPath.<Integer>read(after, "$.sectors")).isEqualTo(5);
        assertThat(JsonPath.<String>read(after, "$.lastCollectedAt")).isNotNull();
    }

    @Test
    @DisplayName("L'usage des référentiels compte les avis en ligne et garde les éléments inutilisés")
    void countsReferenceUsage() throws Exception {
        String id = insertNotice("En ligne", "PUBLIE", "null");
        collect(id, 1);
        insertNotice("Brouillon", "BROUILLON", "null");
        String source = jdbc.queryForObject(
                "select source_id::text from recruitment_notice where id = ?::uuid", String.class, id);
        jdbc.update("update organization set sector = 'ONG' where id = "
                + "(select organization_id from recruitment_notice where id = ?::uuid)", id);
        UUID unused = jdbc.queryForObject(
                "insert into category (code, name_fr, name_en) values ('INUTILE', 'x', 'x') returning id", UUID.class);

        String usage = body(OVERVIEW + "/usage");
        String line = "$.sources[?(@.sourceId == '" + source + "')]";
        assertThat(JsonPath.<List<Integer>>read(usage, line + ".notices")).containsExactly(1);
        assertThat(JsonPath.<List<Integer>>read(usage, line + ".collected")).containsExactly(1);
        assertThat(JsonPath.<List<String>>read(usage, line + ".lastCollectedAt")).doesNotContainNull();
        assertThat(JsonPath.<List<Integer>>read(usage, "$.categories[?(@.categoryId == '" + unused + "')].notices"))
                .containsExactly(0);
        assertThat(JsonPath.<List<String>>read(usage, "$.sectors[*].sector")).hasSize(5);
        assertThat(JsonPath.<List<Integer>>read(usage, "$.sectors[?(@.sector == 'ONG')].published").getFirst())
                .isPositive();
    }

    @Test
    @DisplayName("Un administrateur commercial n'a pas accès à la collecte")
    void refusesCommercial() throws Exception {
        String commercial = bearerFor(Roles.ADMIN_COMMERCIAL);
        call(get(OVERVIEW), commercial).andExpect(status().isForbidden());
        call(get(OVERVIEW + "/usage"), commercial).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").isNotEmpty());
    }

    private void collect(String notice, int daysAgo) {
        jdbc.update("update recruitment_notice set collected_at = now() - make_interval(days => ?), "
                + "collected_url = 'https://exemple.test/' || id where id = ?::uuid", daysAgo, notice);
    }

    private String body(String url) throws Exception {
        return call(get(url), bearer).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static int growth(String before, String after, String path) {
        return JsonPath.<Integer>read(after, path) - JsonPath.<Integer>read(before, path);
    }
}
