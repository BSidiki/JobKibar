package bf.jobkibar.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class JwtPropertiesTest {

    private static final String SECRET = "x".repeat(32);

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "A_REMPLACER", "trente-et-un-caracteres-1234567"})
    void rejectsMissingOrShortSecret(String secret) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties(secret, "issuer", Duration.ofMinutes(15), Duration.ofDays(7), Duration.ofDays(90)))
                .withMessageContaining("JOBKIBAR_JWT_SECRET");
    }

    @Test
    void rejectsNonPositiveDurations() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties(SECRET, "issuer", Duration.ZERO, Duration.ofDays(7), Duration.ofDays(90)))
                .withMessageContaining("JOBKIBAR_JWT_ACCESS_TTL");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties(SECRET, "issuer", Duration.ofMinutes(15), null,
                        Duration.ofDays(90)))
                .withMessageContaining("JOBKIBAR_JWT_REFRESH_TTL");
    }

    @Test
    void rejectsMissingCandidateDuration() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtProperties(
                        SECRET, "issuer", Duration.ofMinutes(15), Duration.ofDays(7), null))
                .withMessageContaining("JOBKIBAR_JWT_CANDIDATE_REFRESH_TTL");
    }

    @Test
    void neverPrintsSecret() {
        assertThat(new JwtProperties(SECRET, "issuer", Duration.ofMinutes(15), Duration.ofDays(7), Duration.ofDays(90)).toString())
                .doesNotContain(SECRET);
    }
}
