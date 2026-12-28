package bf.jobkibar.moderation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import bf.jobkibar.common.exception.ApiException;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReportThrottleTest {

    private static final Instant START = Instant.parse("2026-12-28T12:00:00Z");

    private final Clock clock = mock(Clock.class);
    private final ReportThrottle throttle = new ReportThrottle(clock);

    @BeforeEach
    void startClock() {
        when(clock.instant()).thenReturn(START);
    }

    @Test
    @DisplayName("La limite vaut pour une adresse, jusqu'à la fin de la période, même après le nettoyage")
    void limitsOneAddressUntilPeriodEnds() {
        for (int i = 0; i < ReportThrottle.MAX_REPORTS; i++) {
            throttle.acquire("203.0.113.7");
        }
        throttle.forgetExpired();
        assertBlocked("203.0.113.7");
        assertThatCode(() -> throttle.acquire("203.0.113.8")).doesNotThrowAnyException();

        when(clock.instant()).thenReturn(START.plus(ReportThrottle.PERIOD));
        assertThatCode(() -> throttle.acquire("203.0.113.7")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("En IPv6, tout le réseau /64 partage la limite")
    void groupsIpv6ByNetwork() {
        for (int i = 1; i <= ReportThrottle.MAX_REPORTS; i++) {
            throttle.acquire("2001:db8:0:1::" + i);
        }
        assertBlocked("2001:db8:0:1:ffff::1");
    }

    private void assertBlocked(String address) {
        assertThatExceptionOfType(ApiException.class).isThrownBy(() -> throttle.acquire(address))
                .satisfies(ex -> assertThat(ex.getRetryAfter()).isPositive());
    }
}
