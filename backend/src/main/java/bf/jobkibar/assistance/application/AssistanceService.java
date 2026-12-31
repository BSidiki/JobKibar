package bf.jobkibar.assistance.application;

import bf.jobkibar.assistance.application.WritingProvider.Comment;
import bf.jobkibar.assistance.application.WritingProvider.CvReview;
import bf.jobkibar.assistance.application.WritingProvider.Interview;
import bf.jobkibar.assistance.application.WritingProvider.InterviewReview;
import bf.jobkibar.assistance.application.WritingProvider.Letter;
import bf.jobkibar.assistance.application.WritingProvider.LetterOrder;
import bf.jobkibar.assistance.application.WritingProvider.Question;
import bf.jobkibar.assistance.application.WritingProvider.Suggestion;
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
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.function.BiFunction;
import java.util.function.Function;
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
    private static final String CV = "CV";
    private static final String INTERVIEW = "ENTRETIEN";
    private static final String INTERVIEW_REVIEW = "ENTRETIEN_BILAN";

    /**
     * Premier texte d'accord qui parle aussi des réponses aux entretiens simulés. Un accord donné sur un texte plus ancien ne vaut plus. Les
     * versions sont des dates : elles se comparent comme des textes.
     */
    private static final String CONSENT_SINCE = "2026-12-31-2";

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
     * @param cvLimit     améliorations de CV par mois
     * @param interviewLimit       entretiens simulés par mois
     * @param interviewReviewLimit bilans d'entretien par mois
     */
    public record Assistance(boolean open, boolean consent, String recipientFr, String recipientEn, int letterLimit,
            int lettersUsed, int cvLimit, int cvUsed, int interviewLimit, int interviewsUsed, int interviewReviewLimit,
            int interviewReviewsUsed) {
    }

    /**
     * @param body        salutation, paragraphes et formule finale, séparés par une ligne vide ; sans signature
     * @param missing     ce que l'offre demande et que le parcours ne montre pas
     * @param lettersUsed lettres du mois, celle-ci comprise
     */
    public record WrittenLetter(String subject, String body, List<String> missing, int letterLimit, int lettersUsed) {
    }

    /** @param used améliorations du mois, celle-ci comprise */
    public record ImprovedCv(List<Suggestion> suggestions, List<String> advice, int limit, int used) {
    }

    /** @param used entretiens du mois, celui-ci compris */
    public record StartedInterview(List<Question> questions, int limit, int used) {
    }

    /** @param used bilans du mois, celui-ci compris */
    public record ReviewedInterview(String summary, List<Comment> comments, List<String> oral, int limit, int used) {
    }

    /** Vrai si un prestataire est configuré, même quand la dépense du mois est atteinte. */
    public boolean isOffered() {
        return provider != null;
    }

    public Assistance status(UUID userId) {
        int limit = properties.lettersPerMonth();
        if (provider == null) {
            return new Assistance(false, false, null, null, limit, 0, properties.cvPerMonth(), 0,
                    properties.interviewsPerMonth(), 0, reviewLimit(), 0);
        }
        LocalDate month = month();
        return new Assistance(withinBudget(month), hasConsent(userId), provider.recipient().fr(),
                provider.recipient().en(), limit, ledger.used(userId, LETTER, month), properties.cvPerMonth(),
                ledger.used(userId, CV, month), properties.interviewsPerMonth(), ledger.used(userId, INTERVIEW, month),
                reviewLimit(), ledger.used(userId, INTERVIEW_REVIEW, month));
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
        checkAccess(userId);
        LetterOrder order = order(notices.get(request.noticeId()), request);
        int limit = properties.lettersPerMonth();
        return run(userId, LETTER, limit, () -> provider.writeLetter(order),
                "Vous avez utilisé toutes vos lettres de ce mois.",
                (letter, used) -> new WrittenLetter(letter.subject(), body(letter), letter.missing(), limit, used));
    }

    public ImprovedCv improveCv(UUID userId, CvRequest request) {
        checkAccess(userId);
        int limit = properties.cvPerMonth();
        return run(userId, CV, limit, () -> provider.improveCv(request),
                "Vous avez utilisé toutes vos améliorations de CV de ce mois.",
                (review, used) -> new ImprovedCv(usable(review, request), review.advice(), limit, used));
    }

    public StartedInterview startInterview(UUID userId, InterviewRequest request) {
        checkAccess(userId);
        Interview interview = interview(request);
        int limit = properties.interviewsPerMonth();
        return run(userId, INTERVIEW, limit, () -> provider.askQuestions(interview),
                "Vous avez utilisé tous vos entretiens simulés de ce mois.",
                (questions, used) -> new StartedInterview(questions, limit, used));
    }

    public ReviewedInterview reviewInterview(UUID userId, InterviewReviewRequest request) {
        checkAccess(userId);
        Interview interview = interview(request.interview());
        int limit = reviewLimit();
        return run(userId, INTERVIEW_REVIEW, limit, () -> provider.reviewAnswers(interview, request.answers()),
                "Vous avez utilisé tous vos bilans d'entretien de ce mois.",
                (review, used) -> new ReviewedInterview(review.summary(), usable(review, request), review.oral(), limit,
                        used));
    }

    /** Deux bilans par entretien : le second juge les réponses retravaillées. */
    private int reviewLimit() {
        return 2 * properties.interviewsPerMonth();
    }

    private void checkAccess(UUID userId) {
        if (provider == null || !withinBudget(month())) {
            throw ApiException.unavailable(UNAVAILABLE);
        }
        if (!premium.isPremium(userId)) {
            throw new ApiException(ErrorCode.PREMIUM_REQUIRED);
        }
        if (!hasConsent(userId)) {
            throw ApiException.conflict("Acceptez d'abord l'envoi de vos textes au prestataire.");
        }
    }

    private boolean hasConsent(UUID userId) {
        return ledger.hasConsent(userId, provider.code(), CONSENT_SINCE);
    }

    private interface Call<T> {
        Written<T> run() throws WritingException;
    }

    /** Compte l'utilisation, appelle le prestataire, puis rend l'utilisation si rien d'exploitable n'est revenu. */
    private <T, R> R run(UUID userId, String feature, int limit, Call<T> call, String limitReached,
            BiFunction<T, Integer, R> answer) {
        LocalDate month = month();
        if (!slots.tryAcquire()) {
            throw ApiException.unavailable(UNAVAILABLE);
        }
        boolean reserved = false;
        boolean count = false;
        try {
            reserved = ledger.reserve(userId, feature, month, limit);
            if (!reserved) {
                throw ApiException.tooManyRequests(limitReached, untilNextMonth());
            }
            Written<T> written = call.run();
            count = true;
            ledger.spend(month, written.costMicros());
            return answer.apply(written.result(), ledger.used(userId, feature, month));
        } catch (WritingException ex) {
            log.warn("{} : aucun texte de {} : {}", feature, provider.code(), ex.getMessage());
            if (ex.getCostMicros() > 0) {
                ledger.spend(month, ex.getCostMicros());
            }
            // Un refus compte : sinon une même demande refusée, répétée, épuiserait le plafond commun.
            count = ex.isRefused();
            throw ex.isRefused()
                    ? ApiException.conflict("Le prestataire a refusé cette demande. Vérifiez le contenu de votre CV.")
                    : ApiException.unavailable(UNAVAILABLE);
        } finally {
            if (reserved && !count) {
                ledger.giveBack(userId, feature, month);
            }
            slots.release();
        }
    }

    /** Une proposition par texte connu, différente de lui et qui tient dans la place prévue. */
    private static List<Suggestion> usable(CvReview review, CvRequest request) {
        Map<String, CvRequest.Part> parts = request.parts().stream()
                .collect(Collectors.toMap(CvRequest.Part::id, Function.identity()));
        Set<String> seen = new HashSet<>();
        return review.suggestions().stream()
                .map(one -> new Suggestion(one.id(), one.text().strip(), one.reason().strip()))
                .filter(one -> {
                    CvRequest.Part part = parts.get(one.id());
                    return part != null && !one.text().isEmpty() && one.text().length() <= part.maxLength()
                            && !one.text().equals(part.text().strip()) && seen.add(one.id());
                })
                .toList();
    }

    /** Un commentaire par question connue. */
    private static List<Comment> usable(InterviewReview review, InterviewReviewRequest request) {
        Set<Integer> seen = new HashSet<>();
        return review.comments().stream()
                .filter(one -> one.number() >= 1 && one.number() <= request.answers().size() && seen.add(one.number()))
                .sorted(Comparator.comparingInt(Comment::number))
                .toList();
    }

    private Interview interview(InterviewRequest request) {
        String cv = request.cv() == null ? "" : request.cv().strip();
        if (request.noticeId() != null) {
            try {
                PublicNoticeDetail notice = notices.get(request.noticeId());
                return new Interview(notice.title(), notice.organization().name(), details(notice), request.language(), cv);
            } catch (ApiException ex) {
                if (ex.getCode() != ErrorCode.NOT_FOUND) {
                    throw ex;
                }
            }
        }
        return new Interview(request.jobTitle().strip(), "", "", request.language(), cv);
    }

    private static String details(PublicNoticeDetail notice) {
        String details = Stream.of(notice.locality(), notice.educationLevel(), notice.description())
                .filter(text -> text != null && !text.isBlank()).collect(Collectors.joining("\n"));
        return details.substring(0, Math.min(details.length(), NOTICE_MAX_LENGTH));
    }

    private static LetterOrder order(PublicNoticeDetail notice, LetterRequest request) {
        return new LetterOrder(notice.title(), notice.organization().name(), details(notice), request.language(),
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
