package bf.jobkibar.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import bf.jobkibar.identity.domain.AccountType;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoginThrottleTest {

    private static final String ADDRESS = "203.0.113.7";
    private static final String EMAIL = "admin@test.jobkibar";
    private static final Supplier<String> WRONG = () -> {
        throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
    };

    private final MutableClock clock = new MutableClock();
    private final LoginThrottle throttle = new LoginThrottle(clock);

    @Test
    @DisplayName("Le compte est fermé à cette adresse seulement, jusqu'à la fin de la période")
    void blocksAccountFromAddressUntilPeriodEnds() {
        fail(ADDRESS, EMAIL, 4);
        fail(ADDRESS, " ADMIN@test.jobkibar", 1);

        assertBlocked(ADDRESS, EMAIL);
        assertOpen(ADDRESS, "autre@test.jobkibar");
        assertOpen("203.0.113.8", EMAIL);

        clock.advance(LoginThrottle.PERIOD.minusSeconds(1));
        assertBlocked(ADDRESS, EMAIL);
        clock.advance(Duration.ofSeconds(1));
        assertOpen(ADDRESS, EMAIL);
    }

    @Test
    @DisplayName("Essayer beaucoup de comptes ferme l'adresse")
    void blocksAddressTryingManyAccounts() {
        for (int i = 0; i < LoginThrottle.MAX_ADMIN_FAILURES_PER_ADDRESS; i++) {
            fail(ADDRESS, i + "@test.jobkibar", 1);
        }
        assertBlocked(ADDRESS, EMAIL);
        assertOpen("203.0.113.8", EMAIL);
    }

    @Test
    @DisplayName("Les échecs des candidats ne bloquent pas les administrateurs derrière la même adresse")
    void countsCandidatesApart() {
        for (int i = 0; i < LoginThrottle.MAX_CANDIDATE_FAILURES_PER_ADDRESS; i++) {
            String email = i + "@test.jobkibar";
            assertThatExceptionOfType(ApiException.class)
                    .isThrownBy(() -> throttle.guard(AccountType.CANDIDATE, ADDRESS, email, WRONG))
                    .satisfies(ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS));
        }
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> throttle.guard(AccountType.CANDIDATE, ADDRESS, EMAIL, () -> "ok"))
                .satisfies(ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.TOO_MANY_REQUESTS));
        assertOpen(ADDRESS, EMAIL);
    }

    @Test
    @DisplayName("Une connexion réussie efface les échecs du compte, et les succès ne consomment rien")
    void successResetsAccount() {
        fail(ADDRESS, EMAIL, 4);
        for (int i = 0; i < 50; i++) {
            assertOpen(ADDRESS, EMAIL);
        }
        fail(ADDRESS, EMAIL, 4);
        assertOpen(ADDRESS, EMAIL);
    }

    @Test
    @DisplayName("Une panne du serveur n'est pas comptée comme un échec")
    void outageIsNotCounted() {
        for (int i = 0; i < 30; i++) {
            assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() ->
                    throttle.guard(AccountType.ADMIN, ADDRESS, EMAIL, () -> {
                        throw new IllegalStateException("base injoignable");
                    }));
        }
        assertOpen(ADDRESS, EMAIL);
    }

    @Test
    @DisplayName("En IPv6, changer d'adresse dans le même réseau /64 ne remet pas le compteur à zéro")
    void groupsIpv6ByNetwork() {
        for (int i = 1; i <= LoginThrottle.MAX_FAILURES_PER_ACCOUNT; i++) {
            fail("2001:db8:0:1::" + i, EMAIL, 1);
        }
        assertBlocked("2001:db8:0:1:ffff::1", EMAIL);
        assertOpen("2001:db8:0:2::1", EMAIL);
    }

    @Test
    void cleanupKeepsActiveCounters() {
        fail(ADDRESS, EMAIL, 5);
        throttle.forgetExpired();
        assertBlocked(ADDRESS, EMAIL);
    }

    private void fail(String address, String email, int times) {
        for (int i = 0; i < times; i++) {
            assertThatExceptionOfType(ApiException.class).isThrownBy(() -> throttle.guard(AccountType.ADMIN, address, email, WRONG))
                    .satisfies(ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS));
        }
    }

    private void assertOpen(String address, String email) {
        assertThat(throttle.guard(AccountType.ADMIN, address, email, () -> "ok")).isEqualTo("ok");
    }

    private void assertBlocked(String address, String email) {
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> throttle.guard(AccountType.ADMIN, address, email, () -> "ok"))
                .satisfies(ex -> {
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.TOO_MANY_REQUESTS);
                    assertThat(ex.getRetryAfter()).isPositive().isLessThanOrEqualTo(
                            LoginThrottle.PERIOD.plusSeconds(1));
                });
    }

    private static final class MutableClock extends Clock {

        private Instant now = Instant.parse("2026-12-28T12:00:00Z");

        private void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
