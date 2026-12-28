package bf.jobkibar.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CollectorPropertiesTest {

    private static final String KEY = "0123456789abcdef0123456789abcdef";

    @Test
    @DisplayName("Sans clé configurée, aucune valeur n'ouvre la collecte")
    void closedWithoutKey() {
        for (String missing : new String[] {null, "", "  "}) {
            CollectorProperties properties = new CollectorProperties(missing, 1);
            assertThat(properties.accepts("")).isFalse();
            assertThat(properties.accepts(KEY)).isFalse();
        }
    }

    @Test
    void acceptsOnlyTheExactKey() {
        CollectorProperties properties = new CollectorProperties(KEY, 1);
        assertThat(properties.accepts(KEY)).isTrue();
        assertThat(properties.accepts(KEY + "0")).isFalse();
        assertThat(properties.accepts(KEY.toUpperCase())).isFalse();
    }

    @Test
    void refusesWeakKeyAndNeverPrintsIt() {
        assertThatIllegalArgumentException().isThrownBy(() -> new CollectorProperties("A_REMPLACER", 1))
                .withMessageContaining("JOBKIBAR_COLLECTOR_KEY");
        assertThatIllegalArgumentException().isThrownBy(() -> new CollectorProperties(KEY, 0))
                .withMessageContaining("JOBKIBAR_COLLECTOR_DAILY_LIMIT");
        assertThat(new CollectorProperties(KEY, 1).toString()).doesNotContain(KEY);
    }
}
