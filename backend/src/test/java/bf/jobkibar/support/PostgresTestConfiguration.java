package bf.jobkibar.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

/**
 * PostgreSQL jetable, initialisé par le même script que Docker Compose : l'application s'y connecte
 * avec un utilisateur sans privilège d'administration, comme dans un environnement réel.
 */
@TestConfiguration(proxyBeanMethods = false)
class PostgresTestConfiguration {

    private static final String DATABASE = "jobkibar";
    private static final String USER = "jobkibar_app";
    private static final String PASSWORD = "app-de-test";

    @Bean
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>(DockerImageName.parse("postgres:17.12-alpine"))
                .withEnv("JOBKIBAR_DB_NAME", DATABASE)
                .withEnv("JOBKIBAR_DB_USER", USER)
                .withEnv("JOBKIBAR_DB_PASSWORD", PASSWORD)
                .withCopyFileToContainer(
                        MountableFile.forHostPath("../infrastructure/postgres/init/01-create-app-database.sh", 0755),
                        "/docker-entrypoint-initdb.d/01-create-app-database.sh");
    }

    @Bean
    DynamicPropertyRegistrar databaseProperties(PostgreSQLContainer<?> postgres) {
        return registry -> {
            registry.add("spring.datasource.url", () -> "jdbc:postgresql://" + postgres.getHost() + ":"
                    + postgres.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT) + "/" + DATABASE);
            registry.add("spring.datasource.username", () -> USER);
            registry.add("spring.datasource.password", () -> PASSWORD);
        };
    }
}
