package bf.jobkibar.notification.application;

import bf.jobkibar.common.mail.Mailer;
import bf.jobkibar.identity.application.UserDirectory;
import bf.jobkibar.notification.domain.AlertRecipient;
import bf.jobkibar.notification.domain.SavedSearch;
import bf.jobkibar.notification.infrastructure.AlertRecipientRepository;
import bf.jobkibar.notification.infrastructure.SavedSearchRepository;
import bf.jobkibar.recruitment.application.NoticeSearchCriteria;
import bf.jobkibar.recruitment.application.PublicNoticeService;
import bf.jobkibar.recruitment.application.PublicNoticeSummary;
import bf.jobkibar.recruitment.domain.NoticeType;
import bf.jobkibar.settings.application.PlatformSettingsService;
import bf.jobkibar.subscription.application.PremiumAccess;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Annonce par e-mail les nouveaux avis qui répondent aux recherches enregistrées, en un seul message par candidat.
 * Prévu pour une seule instance de l'API.
 */
@Service
public class AlertService {

    /** Au-delà, un avis n'est plus une nouveauté : il n'est plus annoncé, et l'historique des envois l'oublie. */
    static final Duration NOVELTY = Duration.ofDays(30);
    static final int NOTICES_PER_SEARCH = 10;
    /** Autant d'échecs de suite viennent du fournisseur, pas des destinataires. */
    private static final int MAX_CONSECUTIVE_FAILURES = 3;

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);

    private final SavedSearchRepository searches;
    private final AlertRecipientRepository recipients;
    private final PublicNoticeService notices;
    private final UserDirectory users;
    private final PremiumAccess premium;
    private final Mailer mailer;
    private final AlertProperties properties;
    private final PlatformSettingsService settings;
    private final TransactionTemplate transaction;
    private final Clock clock;

    AlertService(SavedSearchRepository searches, AlertRecipientRepository recipients, PublicNoticeService notices,
            UserDirectory users, PremiumAccess premium, Mailer mailer, AlertProperties properties,
            PlatformSettingsService settings, TransactionTemplate transaction, Clock clock) {
        this.searches = searches;
        this.recipients = recipients;
        this.notices = notices;
        this.users = users;
        this.premium = premium;
        this.mailer = mailer;
        this.properties = properties;
        this.settings = settings;
        this.transaction = transaction;
        this.clock = clock;
        if (mailer.isConfigured() && !properties.isConfigured()) {
            log.warn("JOBKIBAR_PUBLIC_URL absente : aucune alerte ne sera envoyée.");
        }
    }

    /**
     * Traite les candidats qui ne l'ont pas été depuis l'intervalle prévu et renvoie le nombre d'e-mails partis. Ceux
     * que la limite d'envoi laisse de côté passent en premier la fois suivante, sans perdre d'avis.
     */
    public int sendDue() {
        if (!mailer.isConfigured() || !properties.isConfigured() || !settings.current().isAlertEmailsEnabled()) {
            return 0;
        }
        Instant start = clock.instant();
        Instant previousPeriod = start.minus(properties.interval());
        recipients.forgetAlertedBefore(start.minus(NOVELTY));
        long allowance = properties.dailyLimit() - recipients.countSentAfter(previousPeriod);
        int sent = 0;
        int failures = 0;
        for (AlertRecipient recipient : due(start)) {
            UUID userId = recipient.getUserId();
            // Pas encore vérifiée, l'adresse le sera peut-être d'ici au prochain passage.
            Optional<String> email = users.verifiedCandidateEmail(userId);
            if (email.isEmpty()) {
                continue;
            }
            AlertDigest digest = transaction.execute(status -> digestFor(userId, recipient.getMutedTypes()));
            if (digest.isEmpty()) {
                recipients.markChecked(userId, clock.instant());
                continue;
            }
            if (sent >= allowance) {
                log.warn("Limite d'e-mails d'alerte atteinte : les candidats restants attendront.");
                break;
            }
            try {
                send(email.get(), digest, recipient);
                sent++;
                failures = 0;
            } catch (RuntimeException ex) {
                // L'échec d'un destinataire ne retarde que lui. Ses avis restent à annoncer.
                log.error("Alerte non envoyée au candidat {}", userId, ex);
                recipients.markChecked(userId, clock.instant());
                if (++failures == MAX_CONSECUTIVE_FAILURES) {
                    log.error("Envoi des alertes interrompu jusqu'au prochain passage.");
                    break;
                }
            }
        }
        return sent;
    }

    /** Le rythme choisi, dans la limite de l'abonnement : seul Premium revient plusieurs fois par jour. Ceux qui attendent le plus restent servis en premier. */
    private List<AlertRecipient> due(Instant now) {
        Instant previousPeriod = now.minus(properties.interval());
        List<AlertRecipient> candidates = recipients.findDue(now.minus(properties.premiumInterval()));
        Set<UUID> subscribers = premium.premiumAmong(candidates.stream().map(AlertRecipient::getUserId).toList());
        return candidates.stream()
                .filter(recipient -> recipient.getLastCheckedAt() == null
                        || !recipient.getLastCheckedAt().isAfter(switch (recipient.getAlertFrequency()) {
                            case IMMEDIATE -> subscribers.contains(recipient.getUserId())
                                    ? now.minus(properties.premiumInterval()) : previousPeriod;
                            case QUOTIDIENNE -> previousPeriod;
                            // Comme pour un jour, un peu moins que la durée exacte : l'heure ne glisse pas.
                            case HEBDOMADAIRE -> previousPeriod.minus(Duration.ofDays(6));
                        }))
                .toList();
    }

    private AlertDigest digestFor(UUID userId, Set<NoticeType> muted) {
        Instant oldest = clock.instant().minus(NOVELTY);
        Set<UUID> known = recipients.findAlertedNotices(userId);
        List<AlertDigest.Section> sections = new ArrayList<>();
        for (SavedSearch search : searches.findByUserIdAndAlertSinceNotNullOrderByCreatedAt(userId)) {
            Instant since = search.getAlertSince().isAfter(oldest) ? search.getAlertSince() : oldest;
            Optional<NoticeSearchCriteria> criteria = criteriaOf(search, muted);
            if (criteria.isEmpty()) {
                continue;
            }
            Page<PublicNoticeSummary> found =
                    notices.publishedSince(criteria.get(), since, known, NOTICES_PER_SEARCH);
            if (found.hasContent()) {
                sections.add(new AlertDigest.Section(search.getId(), search.getName(), found.getContent(),
                        found.getTotalElements() - found.getNumberOfElements()));
                found.forEach(notice -> known.add(notice.id()));
            }
        }
        return new AlertDigest(sections);
    }

    /** L'envoi, qui peut durer plusieurs secondes, reste hors de la transaction. */
    private void send(String email, AlertDigest digest, AlertRecipient recipient) {
        String unsubscribeUrl = properties.publicUrl() + "/api/v1/public/alerts/unsubscribe?key="
                + recipient.getUnsubscribeKey() + "&lang=" + recipient.getLanguage();
        AlertMessage message = AlertMessage.of(digest, recipient.getLanguage(), unsubscribeUrl);
        mailer.sendWithUnsubscribe(email, message.subject(), message.text(), unsubscribeUrl);
        transaction.executeWithoutResult(status -> {
            Instant now = clock.instant();
            recipients.markSent(recipient.getUserId(), now);
            recipients.recordAlerted(recipient.getUserId(), digest.noticeIds(), now);
            // Les avis non cités sont signalés par leur nombre : ils ne reviennent pas le lendemain.
            digest.sections().stream().filter(section -> section.others() > 0)
                    .forEach(section -> searches.advanceAlert(section.searchId(), section.oldest()));
        });
    }

    /**
     * Critères sans les sortes d'offres à taire, ou rien si la recherche ne porte que sur elles. Un avis de type inconnu
     * n'est alors plus annoncé : rien ne dit qu'il n'est pas d'une sorte à taire.
     */
    static Optional<NoticeSearchCriteria> criteriaOf(SavedSearch search, Set<NoticeType> muted) {
        List<NoticeType> types = search.getTypes();
        if (!muted.isEmpty()) {
            types = (types.isEmpty() ? Arrays.asList(NoticeType.values()) : types).stream()
                    .filter(type -> !muted.contains(type)).toList();
            if (types.isEmpty()) {
                return Optional.empty();
            }
        }
        return Optional.of(new NoticeSearchCriteria(search.getKeywords(), search.getCountries(), search.getCategories(),
                types, search.getSectors(),
                search.getOrganization() == null ? null : search.getOrganization().getId(), search.getEducationLevel(), search.getLocality(), null, null, null, null));
    }
}
