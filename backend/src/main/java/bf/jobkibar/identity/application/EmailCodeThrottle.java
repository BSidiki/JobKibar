package bf.jobkibar.identity.application;

import bf.jobkibar.common.security.AddressQuota;
import java.time.Clock;
import java.time.Duration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Limite les codes demandés depuis une même adresse, pour qu'elle ne vide pas à elle seule le quota du fournisseur. */
@Component
class EmailCodeThrottle {

    static final int MAX_REQUESTS = 20;
    static final Duration PERIOD = Duration.ofHours(1);

    private final AddressQuota quota;

    EmailCodeThrottle(Clock clock) {
        this.quota = new AddressQuota(clock, MAX_REQUESTS, PERIOD, "Trop de codes demandés. Réessayez plus tard.");
    }

    void acquire(String address) {
        quota.acquire(address);
    }

    @Scheduled(fixedDelayString = "PT15M")
    void forgetExpired() {
        quota.forgetExpired();
    }
}
