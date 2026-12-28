package bf.jobkibar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bf.jobkibar.support.IntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

/** Le démarrage du contexte prouve déjà que l'application démarre et que le schéma correspond aux entités. */
class DatabaseIT extends IntegrationTest {

    @Autowired
    private Flyway flyway;

    @Test
    @DisplayName("L'application est connectée à PostgreSQL 17 avec un utilisateur non privilégié")
    void connectsToPostgres17AsUnprivilegedUser() {
        assertThat(jdbc.queryForObject("show server_version_num", Integer.class)).isBetween(170000, 179999);
        assertThat(jdbc.queryForObject("select current_user", String.class)).isEqualTo("jobkibar_app");
        assertThat(jdbc.queryForObject(
                "select rolsuper or rolcreatedb or rolcreaterole from pg_roles where rolname = current_user",
                Boolean.class)).isFalse();
    }

    @Test
    @DisplayName("Flyway a appliqué toutes les migrations sur la base vierge")
    void appliesAllMigrations() {
        assertThat(flyway.info().applied()).hasSize(flyway.info().all().length).hasSizeGreaterThanOrEqualTo(3);
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
    }

    @Test
    void seedsThreeCountries() {
        assertThat(jdbc.queryForList("select code || '=' || name_fr from country where code in ('BF','ML','NE')"
                + " order by code", String.class))
                .containsExactly("BF=Burkina Faso", "ML=Mali", "NE=Niger");
    }

    @Test
    void seedsThreeRoles() {
        assertThat(jdbc.queryForList("select code from app_role order by code", String.class))
                .containsExactly("ADMIN_COMMERCIAL", "ADMIN_RECRUITMENT", "SUPER_ADMIN");
    }

    @Test
    @DisplayName("Les 16 catégories validées sont présentes, dans les deux langues")
    void seedsCategories() {
        assertThat(jdbc.queryForObject("select count(*) from category where active and name_fr <> name_en",
                Integer.class)).isEqualTo(16);
    }

    @Test
    @DisplayName("La base refuse elle-même les données incohérentes")
    void enforcesConstraints() {
        assertRejected("insert into country (code, name_fr, name_en) values ('BF', 'x', 'x')", "uk_country_code");
        assertRejected("insert into country (code, name_fr, name_en) values ('b1', 'x', 'x')", "ck_country_code");
        assertRejected("insert into source (name, url) values ('x', 'javascript:alert(1)')", "ck_source_url");
        assertRejected("insert into organization (name, country_id) values ('x', gen_random_uuid())",
                "fk_organization_country");
        assertRejected("insert into app_user (email, password_hash, full_name) values ('A@b.c', 'x', 'x')",
                "ck_app_user_email");
    }

    private void assertRejected(String sql, String constraint) {
        assertThatThrownBy(() -> jdbc.update(sql))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
