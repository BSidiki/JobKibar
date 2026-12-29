package bf.jobkibar.common.security;

import bf.jobkibar.common.exception.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Nombre d'opérations acceptées par période depuis une même adresse. Choisir un seuil large : les opérateurs mobiles
 * font passer beaucoup d'abonnés par la même adresse. Les compteurs sont en mémoire, pour une seule instance de l'API.
 */
public final class AddressQuota {

    private final Clock clock;
    private final int limit;
    private final Duration period;
    private final String refusal;
    private final Map<String, Counter> counters = new HashMap<>();

    /** @param refusal message renvoyé au client une fois la limite atteinte */
    public AddressQuota(Clock clock, int limit, Duration period, String refusal) {
        this.clock = clock;
        this.limit = limit;
        this.period = period;
        this.refusal = refusal;
    }

    /** Compte une opération, ou la refuse si l'adresse a atteint sa limite. */
    public synchronized void acquire(String address) {
        Instant now = clock.instant();
        Counter counter = counters.compute(ClientNetwork.of(address), (key, current) ->
                current == null || current.isOver(now) ? new Counter(now.plus(period)) : current);
        if (counter.used >= limit) {
            throw ApiException.tooManyRequests(refusal,
                    Duration.ofSeconds(Duration.between(now, counter.end).toSeconds() + 1));
        }
        counter.used++;
    }

    public synchronized void forgetExpired() {
        Instant now = clock.instant();
        counters.values().removeIf(counter -> counter.isOver(now));
    }

    private static final class Counter {

        private final Instant end;
        private int used;

        private Counter(Instant end) {
            this.end = end;
        }

        private boolean isOver(Instant now) {
            return !now.isBefore(end);
        }
    }
}
