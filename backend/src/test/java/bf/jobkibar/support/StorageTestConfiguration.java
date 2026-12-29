package bf.jobkibar.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/** Serveur S3 jetable, de même version que celui du poste de développement (infrastructure/docker-compose.yml). */
@TestConfiguration(proxyBeanMethods = false)
class StorageTestConfiguration {

    private static final int PORT = 7070;
    private static final String BUCKET = "documents-test";
    private static final String ACCESS_KEY = "acces-de-test";
    private static final String SECRET_KEY = "secret-de-test";

    @Bean
    GenericContainer<?> storage() {
        return new GenericContainer<>(DockerImageName.parse("versity/versitygw:v1.12.0"))
                .withEnv("ROOT_ACCESS_KEY", ACCESS_KEY)
                .withEnv("ROOT_SECRET_KEY", SECRET_KEY)
                .withEnv("VGW_HEALTH", "/health")
                // Chaque dossier est un bucket.
                .withCreateContainerCmdModifier(command -> command.withEntrypoint("sh", "-c"))
                .withCommand(new String[] {"mkdir -p /data/" + BUCKET + " && exec versitygw posix /data"})
                .withExposedPorts(PORT)
                .waitingFor(Wait.forHttp("/health"));
    }

    @Bean
    DynamicPropertyRegistrar storageProperties(GenericContainer<?> storage) {
        return registry -> {
            registry.add("jobkibar.storage.endpoint",
                    () -> "http://" + storage.getHost() + ":" + storage.getMappedPort(PORT));
            registry.add("jobkibar.storage.region", () -> "us-east-1");
            registry.add("jobkibar.storage.bucket", () -> BUCKET);
            registry.add("jobkibar.storage.access-key", () -> ACCESS_KEY);
            registry.add("jobkibar.storage.secret-key", () -> SECRET_KEY);
        };
    }
}
