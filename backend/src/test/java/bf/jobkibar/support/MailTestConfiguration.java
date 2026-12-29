package bf.jobkibar.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/** Boîte de réception jetable, de même version que celle du poste de développement (infrastructure/docker-compose.yml). */
@TestConfiguration(proxyBeanMethods = false)
class MailTestConfiguration {

    private static final int SMTP_PORT = 1025;
    private static final int WEB_PORT = 8025;

    @Bean
    GenericContainer<?> mailbox() {
        return new GenericContainer<>(DockerImageName.parse("axllent/mailpit:v1.35.1"))
                .withExposedPorts(SMTP_PORT, WEB_PORT)
                .waitingFor(Wait.forHttp("/readyz").forPort(WEB_PORT));
    }

    @Bean
    DynamicPropertyRegistrar mailProperties(GenericContainer<?> mailbox) {
        return registry -> {
            registry.add("jobkibar.mail.host", mailbox::getHost);
            registry.add("jobkibar.mail.port", () -> mailbox.getMappedPort(SMTP_PORT));
            registry.add("jobkibar.mail.from", () -> "JobKibar <ne-pas-repondre@test.jobkibar>");
        };
    }

    @Bean
    Mailbox mailboxReader(GenericContainer<?> mailbox) {
        return new Mailbox("http://" + mailbox.getHost() + ":" + mailbox.getMappedPort(WEB_PORT));
    }
}
