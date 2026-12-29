package bf.jobkibar.identity.application;

import bf.jobkibar.common.security.AddressQuota;
import java.time.Clock;
import java.time.Duration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Limite les inscriptions venant d'une même adresse, refus compris : la réponse « adresse déjà utilisée » permettrait
 * sinon de vérifier de longues listes d'e-mails.
 */
@Component
class RegistrationThrottle {

    static final int MAX_REGISTRATIONS = 30;
    static final Duration PERIOD = Duration.ofHours(1);

    private final AddressQuota quota;

    RegistrationThrottle(Clock clock) {
        this.quota = new AddressQuota(
                clock, MAX_REGISTRATIONS, PERIOD, "Trop de comptes créés. Réessayez plus tard.");
    }

    void acquire(String address) {
        quota.acquire(address);
    }

    @Scheduled(fixedDelayString = "PT15M")
    void forgetExpired() {
        quota.forgetExpired();
    }
}
