package bf.jobkibar.recruitment;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FavoriteNoticeIT extends IntegrationTest {

    private static final String FAVORITES = "/api/v1/candidate/favorites";

    private String bearer;
    private String noticeId;

    @BeforeEach
    void prepare() throws Exception {
        bearer = candidateBearer();
        noticeId = insertNotice("Avis favori", "PUBLIE", "null");
    }

    @AfterEach
    void cleanUp() {
        deleteInsertedNotices();
    }

    @Test
    @DisplayName("Ajouter et retirer un favori, sans effet la seconde fois")
    void addsAndRemoves() throws Exception {
        String other = insertNotice("Avis favori", "PUBLIE", "current_date + 3");
        for (String id : new String[] {noticeId, noticeId, other}) {
            call(put(FAVORITES + "/" + id), bearer).andExpect(status().isNoContent());
        }
        call(get(FAVORITES + "/ids"), bearer).andExpect(jsonPath("$.noticeIds", contains(other, noticeId)));
        call(get(FAVORITES), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].noticeId", contains(other, noticeId)))
                .andExpect(jsonPath("$.content[0].availability").value("OUVERT"))
                .andExpect(jsonPath("$.content[0].notice.title").value("Avis favori"))
                .andExpect(jsonPath("$.content[0].notice.country.code").value("BF"));
        call(get(FAVORITES).param("sort", "userId"), bearer).andExpect(status().isBadRequest());

        for (int i = 0; i < 2; i++) {
            call(delete(FAVORITES + "/" + other), bearer).andExpect(status().isNoContent());
        }
        call(get(FAVORITES + "/ids"), bearer).andExpect(jsonPath("$.noticeIds", contains(noticeId)));
    }

    @Test
    @DisplayName("Un avis expiré reste lisible dans la liste ; le contenu d'un avis retiré n'est pas montré")
    void keepsUnavailableNotices() throws Exception {
        call(put(FAVORITES + "/" + noticeId), bearer).andExpect(status().isNoContent());

        assertAvailability("deadline = current_date - 2", "EXPIRE", true);
        assertAvailability("status = 'EXPIRE'", "EXPIRE", true);
        for (String hidden : new String[] {"SUSPENDU", "BROUILLON", "ARCHIVE"}) {
            assertAvailability("status = '" + hidden + "'", "RETIRE", false);
        }
        // Déjà favori : redemander l'ajout n'est pas une erreur.
        call(put(FAVORITES + "/" + noticeId), bearer).andExpect(status().isNoContent());
        call(delete(FAVORITES + "/" + noticeId), bearer).andExpect(status().isNoContent());
        call(put(FAVORITES + "/" + noticeId), bearer).andExpect(status().isNotFound());
        call(put(FAVORITES + "/" + UUID.randomUUID()), bearer).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Chacun ne voit que ses favoris, et il faut un compte candidat")
    void isPrivate() throws Exception {
        call(put(FAVORITES + "/" + noticeId), bearer).andExpect(status().isNoContent());
        String other = candidateBearer();
        call(get(FAVORITES), other).andExpect(jsonPath("$.content", hasSize(0)));
        call(delete(FAVORITES + "/" + noticeId), other).andExpect(status().isNoContent());
        call(get(FAVORITES + "/ids"), bearer).andExpect(jsonPath("$.noticeIds", hasSize(1)));

        assertUnauthenticated(mvc.perform(get(FAVORITES)));
        assertUnauthenticated(mvc.perform(put(FAVORITES + "/" + noticeId)));
        call(get(FAVORITES), bearerFor(Roles.SUPER_ADMIN)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Suivre un organisme : nombre d'avis ouverts, retrait, et rien pour les autres candidats")
    void followsOrganizations() throws Exception {
        String organizations = FAVORITES + "/organizations";
        UUID organization = jdbc.queryForObject("select organization_id from recruitment_notice where id = ?",
                UUID.class, UUID.fromString(noticeId));
        jdbc.update("update organization set sector = 'ONG' where id = ?", organization);
        for (int i = 0; i < 2; i++) {
            call(put(organizations + "/" + organization), bearer).andExpect(status().isNoContent());
        }
        call(get(FAVORITES + "/ids"), bearer)
                .andExpect(jsonPath("$.noticeIds", hasSize(0)))
                .andExpect(jsonPath("$.organizationIds", contains(organization.toString())));
        call(get(organizations), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].organization.id").value(organization.toString()))
                .andExpect(jsonPath("$.content[0].sector").value("ONG"))
                .andExpect(jsonPath("$.content[0].openNotices").value(1));
        jdbc.update("update recruitment_notice set deadline = current_date - 1 where organization_id = ?", organization);
        call(get(organizations), bearer).andExpect(jsonPath("$.content[0].openNotices").value(0));
        call(get(organizations), candidateBearer()).andExpect(jsonPath("$.content", hasSize(0)));

        call(put(organizations + "/" + UUID.randomUUID()), bearer).andExpect(status().isNotFound());
        call(delete(organizations + "/" + organization), bearer).andExpect(status().isNoContent());
        call(get(organizations), bearer).andExpect(jsonPath("$.content", hasSize(0)));
        jdbc.update("update organization set active = false where id = ?", organization);
        call(put(organizations + "/" + organization), bearer).andExpect(status().isNotFound());
        assertUnauthenticated(mvc.perform(get(organizations)));
    }

    @Test
    void capsFavorites() throws Exception {
        call(put(FAVORITES + "/" + noticeId), bearer).andExpect(status().isNoContent());
        UUID owner = jdbc.queryForObject("select user_id from favorite_notice where notice_id = ?", UUID.class,
                UUID.fromString(noticeId));
        for (int i = 1; i < 200; i++) {
            jdbc.update("insert into favorite_notice (user_id, notice_id) values (?, ?)", owner,
                    UUID.fromString(insertNotice("Avis favori", "SUSPENDU", "null")));
        }
        call(put(FAVORITES + "/" + insertNotice("Avis favori", "PUBLIE", "null")), bearer)
                .andExpect(status().isConflict());
        call(get(FAVORITES + "/ids"), bearer).andExpect(jsonPath("$.noticeIds", hasSize(200)));
    }

    private void assertAvailability(String change, String expected, boolean readable) throws Exception {
        jdbc.update("update recruitment_notice set " + change + " where id = ?", UUID.fromString(noticeId));
        call(get(FAVORITES), bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].noticeId").value(noticeId))
                .andExpect(jsonPath("$.content[0].availability").value(expected))
                .andExpect(jsonPath("$.content[0].notice" + (readable ? ".title" : "")).value(
                        readable ? "Avis favori" : null));
    }
}
