package bf.jobkibar.assistance.application;

import bf.jobkibar.assistance.application.WritingProvider.Letter;
import bf.jobkibar.assistance.application.WritingProvider.LetterOrder;
import bf.jobkibar.assistance.application.WritingProvider.WritingException;
import bf.jobkibar.assistance.application.WritingProvider.Written;
import bf.jobkibar.assistance.infrastructure.AssistanceLedger;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import bf.jobkibar.recruitment.application.PublicNoticeDetail;
import bf.jobkibar.recruitment.application.PublicNoticeService;
import bf.jobkibar.subscription.application.PremiumAccess;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Règles communes à l'aide par intelligence artificielle : abonnement, accord, limite mensuelle, plafond de dépense. Sans
 * transaction : aucune connexion à la base n'est gardée pendant l'appel au prestataire.
 */
@Service
public class AssistanceService {

    private static final Logger log = LoggerFactory.getLogger(AssistanceService.class);

    private static final String LETTER = "LETTRE";

    /** Un avis plus long est coupé : la fin d'un dossier de candidature n'aide pas à écrire la lettre. */
    private static final int NOTICE_MAX_LENGTH = 20_000;

    /** Rédactions en même temps. Au-delà, elles occuperaient les fils qui servent la consultation des avis. */
    private static final int MAX_CONCURRENT = 20;

    private static final String UNAVAILABLE = "L'aide à la rédaction est momentanément indisponible.";

    private final AssistanceLedger ledger;
    private final PremiumAccess premium;
    private final PublicNoticeService notices;
    private final AssistanceProperties properties;
    private final Clock clock;
    private final WritingProvider provider;
    private final Semaphore slots = new Semaphore(MAX_CONCURRENT);

    AssistanceService(AssistanceLedger ledger, PremiumAccess premium, PublicNoticeService notices,
            AssistanceProperties properties, Clock clock, List<WritingProvider> providers) {
        this.ledger = ledger;
        this.premium = premium;
        this.notices = notices;
        this.properties = properties;
        this.clock = clock;
        this.provider = providers.stream().filter(one -> one.code().equals(properties.provider())).findFirst()
                .orElse(null);
        if (provider == null && !properties.provider().isEmpty()) {
            throw new IllegalArgumentException("JOBKIBAR_AI_PROVIDER : prestataire « " + properties.provider()
                    + " » inconnu.");
        }
    }

    /**
     * @param open        faux si l'aide est fermée ou si la dépense du mois est atteinte
     * @param consent     le candidat a accepté l'envoi de ses textes à ce prestataire
     * @param recipientFr qui reçoit les textes ; nul si aucun prestataire n'est configuré
     * @param letterLimit lettres par mois
     */
    public record Assistance(boolean open, boolean consent, String recipientFr, String recipientEn, int letterLimit,
            int lettersUsed) {
    }

    /**
     * @param body        salutation, paragraphes et formule finale, séparés par une ligne vide ; sans signature
     * @param missing     ce que l'offre demande et que le parcours ne montre pas
     * @param lettersUsed lettres du mois, celle-ci comprise
     */
    public record WrittenLetter(String subject, String body, List<String> missing, int letterLimit, int lettersUsed) {
    }

    /** Vrai si un prestataire est configuré, même quand la dépense du mois est atteinte. */
    public boolean isOffered() {
        return provider != null;
    }

    public Assistance status(UUID userId) {
        int limit = properties.lettersPerMonth();
        if (provider == null) {
            return new Assistance(false, false, null, null, limit, 0);
        }
        LocalDate month = month();
        return new Assistance(withinBudget(month), ledger.hasConsent(userId, provider.code()), provider.recipient().fr(),
                provider.recipient().en(), limit, ledger.used(userId, LETTER, month));
    }

    public void giveConsent(UUID userId, String textVersion) {
        if (provider == null) {
            throw ApiException.unavailable(UNAVAILABLE);
        }
        ledger.giveConsent(userId, provider.code(), textVersion, clock.instant());
    }

    /** Toujours possible, même sans abonnement ou si l'aide est fermée. */
    public void withdrawConsent(UUID userId) {
        ledger.withdrawConsent(userId, clock.instant());
    }

    public WrittenLetter writeLetter(UUID userId, LetterRequest request) {
        LocalDate month = month();
        if (provider == null || !withinBudget(month)) {
            throw ApiException.unavailable(UNAVAILABLE);
        }
        if (!premium.isPremium(userId)) {
            throw new ApiException(ErrorCode.PREMIUM_REQUIRED);
        }
        if (!ledger.hasConsent(userId, provider.code())) {
            throw ApiException.conflict("Acceptez d'abord l'envoi de vos textes au prestataire.");
        }
        PublicNoticeDetail notice = notices.get(request.noticeId());
        if (!slots.tryAcquire()) {
            throw ApiException.unavailable(UNAVAILABLE);
        }
        try {
            if (!ledger.reserve(userId, LETTER, month, properties.lettersPerMonth())) {
                throw ApiException.tooManyRequests("Vous avez utilisé toutes vos lettres de ce mois.", untilNextMonth());
            }
            Letter letter = write(userId, month, order(notice, request));
            return new WrittenLetter(letter.subject(), body(letter), letter.missing(), properties.lettersPerMonth(),
                    ledger.used(userId, LETTER, month));
        } finally {
            slots.release();
        }
    }

    private Letter write(UUID userId, LocalDate month, LetterOrder order) {
        boolean count = false;
        try {
            Written written = provider.writeLetter(order);
            count = true;
            ledger.spend(month, written.costMicros());
            return written.letter();
        } catch (WritingException ex) {
            log.warn("Lettre non rédigée par {} : {}", provider.code(), ex.getMessage());
            if (ex.getCostMicros() > 0) {
                ledger.spend(month, ex.getCostMicros());
            }
            // Un refus compte : sinon une même demande refusée, répétée, épuiserait le plafond commun.
            count = ex.isRefused();
            throw ex.isRefused()
                    ? ApiException.conflict("Le prestataire a refusé cette demande. Vérifiez le contenu de votre CV.")
                    : ApiException.unavailable(UNAVAILABLE);
        } finally {
            if (!count) {
                ledger.giveBack(userId, LETTER, month);
            }
        }
    }

    private static LetterOrder order(PublicNoticeDetail notice, LetterRequest request) {
        String details = Stream.of(notice.locality(), notice.educationLevel(), notice.description())
                .filter(text -> text != null && !text.isBlank()).collect(Collectors.joining("\n"));
        return new LetterOrder(notice.title(), notice.organization().name(),
                details.substring(0, Math.min(details.length(), NOTICE_MAX_LENGTH)), request.language(),
                request.style(), request.cv().strip(), request.note() == null ? "" : request.note().strip());
    }

    private static String body(Letter letter) {
        return Stream.of(Stream.of(letter.greeting()), letter.paragraphs().stream(), Stream.of(letter.closing()))
                .flatMap(part -> part).map(String::strip).filter(part -> !part.isEmpty())
                .collect(Collectors.joining("\n\n"));
    }

    private boolean withinBudget(LocalDate month) {
        return ledger.spentMicros(month) < properties.monthlyBudgetMicros();
    }

    private LocalDate month() {
        return LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC).withDayOfMonth(1);
    }

    private Duration untilNextMonth() {
        Instant next = month().plusMonths(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        return Duration.between(clock.instant(), next);
    }
}
