package bf.jobkibar.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class AlertPropertiesTest {

    @Test
    void acceptsNoAddressAndDropsTrailingSlash() {
        assertThat(properties(null).isConfigured()).isFalse();
        assertThat(properties(" ").isConfigured()).isFalse();
        assertThat(properties("https://exemple.test/").publicUrl()).isEqualTo("https://exemple.test");
    }

    @Test
    void refusesIncompleteAddress() {
        for (String url : new String[] {"exemple.test", "https://", "ftp://exemple.test", "https://a b"}) {
            assertThatIllegalArgumentException().isThrownBy(() -> properties(url))
                    .withMessageContaining("JOBKIBAR_PUBLIC_URL");
        }
    }

    private static AlertProperties properties(String url) {
        return new AlertProperties(url, 200, Duration.ofHours(20), Duration.ofHours(4));
    }
}
