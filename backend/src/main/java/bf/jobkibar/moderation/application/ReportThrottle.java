package bf.jobkibar.moderation.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.security.ClientNetwork;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Limite les signalements venant d'une même adresse. Le seuil reste large, car les opérateurs mobiles font passer
 * beaucoup d'abonnés par la même adresse. Les compteurs sont en mémoire, pour une seule instance de l'API.
 */
@Component
public class ReportThrottle {

    static final int MAX_REPORTS = 20;
    static final Duration PERIOD = Duration.ofHours(1);

    private final Clock clock;
    private final Map<String, Counter> counters = new HashMap<>();

    ReportThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Compte un signalement, ou le refuse si l'adresse a atteint sa limite. */
    public synchronized void acquire(String address) {
        Instant now = clock.instant();
        Counter counter = counters.compute(ClientNetwork.of(address), (key, current) ->
                current == null || current.isOver(now) ? new Counter(now.plus(PERIOD)) : current);
        if (counter.reports >= MAX_REPORTS) {
            throw ApiException.tooManyRequests("Trop de signalements envoyés. Réessayez plus tard.",
                    Duration.ofSeconds(Duration.between(now, counter.end).toSeconds() + 1));
        }
        counter.reports++;
    }

    @Scheduled(fixedDelayString = "PT15M")
    synchronized void forgetExpired() {
        Instant now = clock.instant();
        counters.values().removeIf(counter -> counter.isOver(now));
    }

    private static final class Counter {

        private final Instant end;
        private int reports;

        private Counter(Instant end) {
            this.end = end;
        }

        private boolean isOver(Instant now) {
            return !now.isBefore(end);
        }
    }
}
