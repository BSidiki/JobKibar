package bf.jobkibar.moderation.application;

import bf.jobkibar.common.security.AddressQuota;
import java.time.Clock;
import java.time.Duration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Limite les signalements venant d'une même adresse. */
@Component
public class ReportThrottle {

    static final int MAX_REPORTS = 20;
    static final Duration PERIOD = Duration.ofHours(1);

    private final AddressQuota quota;

    ReportThrottle(Clock clock) {
        this.quota = new AddressQuota(
                clock, MAX_REPORTS, PERIOD, "Trop de signalements envoyés. Réessayez plus tard.");
    }

    /** Compte un signalement, ou le refuse si l'adresse a atteint sa limite. */
    public void acquire(String address) {
        quota.acquire(address);
    }

    @Scheduled(fixedDelayString = "PT15M")
    void forgetExpired() {
        quota.forgetExpired();
    }
}
