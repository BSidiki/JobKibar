package bf.jobkibar.identity.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.identity.domain.AppUser;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Freine la recherche de mots de passe : 5 échecs pour un même compte depuis une même adresse, ou 20 échecs depuis
 * une même adresse tous comptes confondus, ferment la connexion à cette adresse jusqu'à la fin de la période.
 *
 * <p>Un compte n'est jamais bloqué pour tout le monde : il suffirait sinon de connaître l'e-mail d'un administrateur
 * pour l'empêcher de travailler. Les compteurs sont en mémoire : ils valent pour une seule instance de l'API et
 * repartent de zéro à son redémarrage.
 */
@Component
public class LoginThrottle {

    static final int MAX_FAILURES_PER_ACCOUNT = 5;
    static final int MAX_FAILURES_PER_ADDRESS = 20;
    static final Duration PERIOD = Duration.ofMinutes(15);

    private static final Logger log = LoggerFactory.getLogger(LoginThrottle.class);
    private static final int IPV6_NETWORK_BYTES = 8;

    private final Clock clock;
    private final Map<String, Counter> counters = new HashMap<>();

    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /**
     * Exécute la connexion si le quota le permet. L'essai est compté avant d'être exécuté, puis rendu s'il n'a pas
     * échoué sur les identifiants : des essais simultanés ne peuvent donc pas dépasser le quota.
     */
    public <T> T guard(String address, String email, Supplier<T> login) {
        String network = networkOf(address);
        String account = network + ' ' + AppUser.normalizeEmail(email);
        acquire(network, account);
        try {
            T result = login.get();
            succeed(network, account);
            return result;
        } catch (ApiException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            // Panne, par exemple de la base : l'administrateur n'y est pour rien.
            release(network, account);
            throw ex;
        }
    }

    private synchronized void acquire(String network, String account) {
        Instant now = clock.instant();
        Counter byNetwork = current(network, now);
        Counter byAccount = current(account, now);
        Instant until = null;
        if (byNetwork.attempts >= MAX_FAILURES_PER_ADDRESS) {
            until = byNetwork.end;
        } else if (byAccount.attempts >= MAX_FAILURES_PER_ACCOUNT) {
            until = byAccount.end;
        }
        if (until != null) {
            // Arrondi à la seconde supérieure, unité de Retry-After.
            Duration wait = Duration.between(now, until).plusMillis(999).truncatedTo(ChronoUnit.SECONDS);
            long minutes = wait.plusSeconds(59).toMinutes();
            log.warn("Connexion refusée depuis {} : trop d'échecs", network);
            throw ApiException.tooManyRequests("Trop de tentatives de connexion. Réessayez dans " + minutes
                    + (minutes > 1 ? " minutes." : " minute."), wait);
        }
        byNetwork.attempts++;
        byAccount.attempts++;
    }

    private synchronized void succeed(String network, String account) {
        release(network, account);
        counters.remove(account);
    }

    private synchronized void release(String network, String account) {
        counters.computeIfPresent(network, (key, counter) -> counter.release());
        counters.computeIfPresent(account, (key, counter) -> counter.release());
    }

    @Scheduled(fixedDelayString = "PT5M")
    synchronized void forgetExpired() {
        Instant now = clock.instant();
        counters.values().removeIf(counter -> counter.isOver(now));
    }

    private Counter current(String key, Instant now) {
        return counters.compute(key, (ignored, counter) ->
                counter == null || counter.isOver(now) ? new Counter(now.plus(PERIOD)) : counter);
    }

    /** Un abonné IPv6 dispose d'un réseau /64 entier : compter par adresse serait sans effet. */
    private static String networkOf(String address) {
        if (!address.contains(":")) {
            return address;
        }
        try {
            byte[] bytes = InetAddress.getByName(address).getAddress();
            return bytes.length > IPV6_NETWORK_BYTES
                    ? HexFormat.of().formatHex(Arrays.copyOf(bytes, IPV6_NETWORK_BYTES)) + "/64"
                    : address;
        } catch (UnknownHostException ex) {
            return address;
        }
    }

    private static final class Counter {

        private final Instant end;
        private int attempts;

        private Counter(Instant end) {
            this.end = end;
        }

        private boolean isOver(Instant now) {
            return !now.isBefore(end);
        }

        private Counter release() {
            attempts = Math.max(0, attempts - 1);
            return this;
        }
    }
}
