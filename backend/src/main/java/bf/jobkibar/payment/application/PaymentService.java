package bf.jobkibar.payment.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.payment.domain.Payment;
import bf.jobkibar.payment.domain.PaymentMethod;
import bf.jobkibar.payment.domain.PaymentStatus;
import bf.jobkibar.payment.infrastructure.PaymentRepository;
import bf.jobkibar.settings.application.PlatformSettingsService;
import bf.jobkibar.settings.domain.PlatformSettings;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Cycle de vie des paiements en ligne. Seule la réponse du prestataire à {@link MobileMoneyProvider#check} les confirme : ni
 * le retour du client sur le site, ni le contenu d'une notification n'y suffisent. Les dépôts suivent {@link DepositService}.
 */
@Service
public class PaymentService {

    public static final String CURRENCY = "XOF";

    /** Au-delà, un paiement sans issue est abandonné. Une confirmation tardive reste acceptée. */
    static final Duration PATIENCE = Duration.ofHours(24);
    static final int MAX_PER_HOUR = 10;
    private static final int CHECKS_PER_RUN = 100;

    /** Sans 0, O, 1 ni I : la référence peut être dictée au téléphone. */
    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int REFERENCE_LENGTH = 8;

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final Map<String, MobileMoneyProvider> providers;
    private final MobileMoneyProvider current;
    private final PaymentConfirmation confirmation;
    private final PlatformSettingsService settings;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    PaymentService(PaymentRepository payments, List<MobileMoneyProvider> providers, PaymentProperties properties,
            PaymentConfirmation confirmation, PlatformSettingsService settings, TransactionTemplate transaction, Clock clock) {
        this.payments = payments;
        this.providers = providers.stream()
                .collect(Collectors.toMap(MobileMoneyProvider::code, Function.identity()));
        this.current = this.providers.get(properties.provider());
        this.confirmation = confirmation;
        this.settings = settings;
        this.transaction = transaction;
        this.clock = clock;
        if (current == null && !properties.provider().isEmpty()) {
            throw new IllegalArgumentException("JOBKIBAR_PAYMENT_PROVIDER : prestataire « " + properties.provider()
                    + " » inconnu, ou réservé au développement.");
        }
    }

    /** Vrai si un prestataire peut recevoir de nouveaux paiements en ligne, par au moins un moyen autorisé. */
    public boolean isOpen() {
        return !methods().isEmpty();
    }

    /** Moyens de paiement que le prestataire accepte et que l'administration autorise. */
    public List<PaymentMethod> methods() {
        if (current == null) {
            return List.of();
        }
        return current.methods().stream().filter(this::isAllowed).toList();
    }

    /** Vrai si l'administration autorise ce moyen, en ligne comme par dépôt. */
    boolean isAllowed(PaymentMethod method) {
        PlatformSettings allowed = settings.current();
        return switch (method) {
            case ORANGE_MONEY -> allowed.isOrangeMoneyEnabled();
            case MOOV_MONEY -> allowed.isMoovMoneyEnabled();
            case CORIS_MONEY -> allowed.isCorisMoneyEnabled();
            case WAVE -> allowed.isWaveEnabled();
        };
    }

    /** Enregistre un paiement à faire. L'appelant garde son identifiant, puis appelle {@link #open} hors transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Payment create(UUID userId, BigDecimal amount, PaymentMethod method) {
        requireOpen();
        if (!methods().contains(method)) {
            throw ApiException.invalid(List.of(
                    new FieldViolation("method", "UnsupportedMethod", "Ce moyen de paiement n'est pas proposé.")));
        }
        return start(userId, amount, method, current.code());
    }

    /** Enregistre un paiement en attente, quel que soit celui qui le confirmera. */
    @Transactional(propagation = Propagation.MANDATORY)
    Payment start(UUID userId, BigDecimal amount, PaymentMethod method, String provider) {
        if (payments.countByUserIdAndCreatedAtAfter(userId, clock.instant().minus(Duration.ofHours(1))) >= MAX_PER_HOUR) {
            throw ApiException.tooManyRequests(
                    "Trop de paiements commencés. Veuillez réessayer plus tard.", Duration.ofHours(1));
        }
        return payments.save(new Payment(newReference(), userId, amount, CURRENCY, provider, method));
    }

    /** Ouvre la transaction chez le prestataire et renvoie l'adresse de la page de paiement. */
    public String open(Payment payment) {
        requireOpen();
        MobileMoneyProvider.Checkout checkout;
        try {
            checkout = current.open(orderOf(payment));
        } catch (RuntimeException ex) {
            log.error("Paiement {} refusé par le prestataire à l'ouverture", payment.getReference(), ex);
            update(payment.getReference(), locked -> locked.close(PaymentStatus.ECHOUE));
            throw ApiException.unavailable("Le service de paiement ne répond pas. Rien n'a été débité ; réessayez plus tard.");
        }
        update(payment.getReference(), locked -> locked.opened(checkout.token()));
        return checkout.url();
    }

    @Transactional(readOnly = true)
    public Payment get(UUID userId, String reference) {
        return payments.findByReferenceAndUserId(reference, userId)
                .orElseThrow(() -> ApiException.notFound("Ce paiement est introuvable."));
    }

    /** Paiements commencés par cette personne, quelle qu'en soit l'issue, du plus récent au plus ancien. */
    @Transactional(readOnly = true)
    public Page<Payment> history(UUID userId, Pageable pageable) {
        return payments.findByUserIdOrderByCreatedAtDescId(
                userId, PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
    }

    /**
     * Notification d'un prestataire : un simple signal de vérifier. Une référence inconnue ne produit aucune erreur, pour ne
     * rien révéler ; une panne du prestataire remonte, pour qu'il répète sa notification.
     */
    public void receive(String providerCode, String body, HttpHeaders headers) {
        MobileMoneyProvider provider = providers.get(providerCode);
        if (provider == null) {
            throw ApiException.notFound("Ce prestataire est inconnu.");
        }
        String reference = provider.referenceIn(body, headers).orElseThrow(() -> {
            log.warn("Notification de paiement refusée ({})", providerCode);
            return ApiException.invalid(List.of());
        });
        payments.findByReference(reference)
                .filter(payment -> payment.getProvider().equals(providerCode))
                .ifPresent(this::settle);
    }

    /** Rattrape les notifications perdues et abandonne les paiements sans issue. Renvoie le nombre de paiements confirmés. */
    public int checkPending() {
        int confirmed = 0;
        for (Payment payment : payments.findPending(DepositService.PROVIDER, Limit.of(CHECKS_PER_RUN))) {
            String reference = payment.getReference();
            try {
                if (settle(payment)) {
                    confirmed++;
                    continue;
                }
            } catch (RuntimeException ex) {
                log.error("Paiement {} non vérifié", reference, ex);
            }
            boolean abandoned = payment.getCreatedAt().isBefore(clock.instant().minus(PATIENCE));
            update(reference, locked -> {
                locked.checked(clock.instant());
                if (abandoned) {
                    locked.close(PaymentStatus.EXPIRE);
                }
            });
        }
        return confirmed;
    }

    /** Interroge le prestataire, hors transaction, puis applique sa réponse. Renvoie vrai si elle confirme le paiement. */
    private boolean settle(Payment payment) {
        MobileMoneyProvider provider = providers.get(payment.getProvider());
        if (payment.isConfirmed() || payment.getProviderToken() == null || provider == null) {
            return false;
        }
        Transaction found = provider.check(payment.getProviderToken());
        return switch (found.state()) {
            case PENDING -> false;
            case FAILED -> {
                update(payment.getReference(), locked -> locked.close(PaymentStatus.ECHOUE));
                yield false;
            }
            case PAID -> {
                if (!found.matches(orderOf(payment))) {
                    log.error("Paiement {} non confirmé : le prestataire annonce {} {} pour la référence {}",
                            payment.getReference(), found.amount(), found.currency(), found.reference());
                    yield false;
                }
                yield confirm(payment.getReference());
            }
        };
    }

    private boolean confirm(String reference) {
        return Boolean.TRUE.equals(transaction.execute(status -> {
            Payment payment = payments.lockByReference(reference).orElseThrow();
            if (payment.isConfirmed()) {
                return false;
            }
            payment.confirm(clock.instant());
            confirmation.paid(payment.getId());
            log.info("Paiement {} confirmé", reference);
            return true;
        }));
    }

    private void update(String reference, Consumer<Payment> change) {
        transaction.executeWithoutResult(status -> payments.lockByReference(reference).ifPresent(change));
    }

    private void requireOpen() {
        if (!isOpen()) {
            throw ApiException.unavailable("Le paiement n'est pas encore ouvert.");
        }
    }

    private static PaymentOrder orderOf(Payment payment) {
        return new PaymentOrder(payment.getReference(), payment.getAmount(), payment.getCurrency(),
                payment.getMethod());
    }

    /** La date aide à retrouver un paiement ; la suite tirée au sort le distingue des autres du même jour. */
    private String newReference() {
        String day = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC).format(DateTimeFormatter.BASIC_ISO_DATE);
        return random.ints(REFERENCE_LENGTH, 0, ALPHABET.length())
                .mapToObj(index -> String.valueOf(ALPHABET.charAt(index)))
                .collect(Collectors.joining("", "JK-PAY-" + day + "-", ""));
    }
}
