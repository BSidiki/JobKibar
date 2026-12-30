package bf.jobkibar.notification.application;

import bf.jobkibar.candidacy.application.CandidacyResponse;
import bf.jobkibar.candidacy.application.CandidacyService;
import bf.jobkibar.candidacy.application.CandidacyService.Candidacies;
import bf.jobkibar.candidacy.domain.CandidacyStatus;
import bf.jobkibar.identity.application.UserDirectory;
import bf.jobkibar.notification.application.CandidateNotification.Type;
import bf.jobkibar.notification.domain.AlertRecipient;
import bf.jobkibar.notification.domain.SavedSearch;
import bf.jobkibar.notification.infrastructure.AlertRecipientRepository;
import bf.jobkibar.notification.infrastructure.SavedSearchRepository;
import bf.jobkibar.payment.application.DepositService;
import bf.jobkibar.recruitment.application.FavoriteOrganizationService;
import bf.jobkibar.recruitment.application.FavoriteService;
import bf.jobkibar.recruitment.application.NoticeSearchCriteria;
import bf.jobkibar.recruitment.application.PublicNoticeService;
import bf.jobkibar.recruitment.application.PublicNoticeService.DatedSearch;
import bf.jobkibar.recruitment.application.PublicNoticeSummary;
import bf.jobkibar.recruitment.application.WatchedNotice;
import bf.jobkibar.recruitment.domain.NoticeType;
import bf.jobkibar.reference.application.PublicOrganizationResponse;
import bf.jobkibar.subscription.application.PremiumAccess;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notifications lues dans l'application. Rien n'est enregistré : chacune se déduit de l'état actuel des avis, des favoris,
 * des candidatures suivies et de l'abonnement. Un avis retiré ou expiré n'en laisse donc aucune. Indépendant des e-mails d'alerte.
 */
@Service
@Transactional(readOnly = true)
public class NotificationService {

    /** Un rappel arrive autant de jours avant la date limite, puis un autre le dernier jour. */
    static final int REMINDER_DAYS = 3;
    /** À partir de ce nombre, les avis parus le même jour sont réunis. */
    static final int GROUPED_FROM = 3;
    private static final int NOTICES_PER_SEARCH = 50;
    private static final int MAX_NOTIFICATIONS = 100;

    private final SavedSearchRepository searches;
    private final AlertRecipientRepository recipients;
    private final PublicNoticeService notices;
    private final FavoriteService favorites;
    private final FavoriteOrganizationService organizations;
    private final CandidacyService candidacies;
    private final PremiumAccess premium;
    private final DepositService deposits;
    private final UserDirectory users;
    private final Clock clock;

    NotificationService(SavedSearchRepository searches, AlertRecipientRepository recipients,
            PublicNoticeService notices, FavoriteService favorites, FavoriteOrganizationService organizations,
            CandidacyService candidacies, PremiumAccess premium, DepositService deposits, UserDirectory users,
            Clock clock) {
        this.searches = searches;
        this.recipients = recipients;
        this.notices = notices;
        this.favorites = favorites;
        this.organizations = organizations;
        this.candidacies = candidacies;
        this.premium = premium;
        this.deposits = deposits;
        this.users = users;
        this.clock = clock;
    }

    public CandidateNotifications list(UUID userId) {
        AlertRecipient recipient = recipients.findById(userId).orElse(null);
        Instant seen = recipient == null ? null : recipient.getNewsSeenAt();
        Feed feed = new Feed(seen, clock.instant().minus(AlertService.NOVELTY));
        NotificationSettings settings = settingsOf(recipient);

        List<WatchedNotice> watched = favorites.watched(userId);
        if (settings.noticeUpdates()) {
            watched.stream().filter(favorite -> favorite.correctedAt() != null).forEach(favorite -> feed.add(
                    favorite.documentsChanged() ? Type.DOSSIER_MODIFIE : Type.OFFRE_CORRIGEE,
                    favorite.correctedAt(), favorite.notice()));
        }
        if (settings.deadlineReminders()) {
            Set<UUID> followed = remindApplications(feed, userId);
            watched.stream().filter(favorite -> !followed.contains(favorite.notice().id()))
                    .forEach(favorite -> remind(feed, favorite));
        }
        // Un avis déjà gardé n'est pas une nouvelle offre, même publié de nouveau.
        Set<UUID> known = watched.stream().map(favorite -> favorite.notice().id())
                .collect(Collectors.toCollection(HashSet::new));
        addMatches(feed, userId, known, settings.mutedTypes());
        addFollowed(feed, userId, known, settings.mutedTypes());
        addAccount(feed, userId);
        return feed.build();
    }

    @Transactional
    public void markSeen(UUID userId) {
        recipients.markNewsSeen(userId, clock.instant());
    }

    public NotificationSettings settings(UUID userId) {
        return settingsOf(recipients.findById(userId).orElse(null));
    }

    @Transactional
    public void saveSettings(UUID userId, NotificationSettings settings) {
        recipients.saveSettings(userId, settings.deadlineReminders(), settings.noticeUpdates(),
                settings.mutedTypes().stream().map(Enum::name).toArray(String[]::new), settings.frequency().name());
    }

    private static NotificationSettings settingsOf(AlertRecipient recipient) {
        return recipient == null ? NotificationSettings.DEFAULT
                : new NotificationSettings(recipient.isDeadlineReminders(), recipient.isNoticeUpdates(),
                        recipient.getMutedTypes(), recipient.getAlertFrequency());
    }

    private void remind(Feed feed, WatchedNotice favorite) {
        reminderOf(favorite.notice().deadline()).ifPresent(due -> feed.add(Type.DATE_LIMITE,
                due.isAfter(favorite.addedAt()) ? due : favorite.addedAt(), favorite.notice()));
    }

    /**
     * Rappelle les candidatures à envoyer et les entretiens d'un abonné Premium.
     *
     * @return avis dont la date limite n'est plus à rappeler comme favori : déjà rappelée ici, ou candidature envoyée
     */
    private Set<UUID> remindApplications(Feed feed, UUID userId) {
        Candidacies followed = candidacies.list(userId);
        Set<UUID> handled = new HashSet<>();
        for (CandidacyResponse candidacy : followed.applications()) {
            if (candidacy.status() != CandidacyStatus.A_ENVOYER || followed.editable()) {
                handled.add(candidacy.noticeId());
            }
            if (!followed.editable()) {
                continue;
            }
            if (candidacy.status() == CandidacyStatus.A_ENVOYER && candidacy.open()) {
                reminderOf(candidacy.deadline())
                        .ifPresent(due -> feed.addApplication(Type.CANDIDATURE_A_ENVOYER, due, candidacy));
            } else if (candidacy.status() == CandidacyStatus.ENTRETIEN) {
                reminderOf(candidacy.interviewOn())
                        .ifPresent(due -> feed.addApplication(Type.ENTRETIEN_PROCHE, due, candidacy));
            }
        }
        return handled;
    }

    /** Moment du dernier rappel dû avant ce jour ; vide s'il est trop tôt, ou si ce jour est passé. */
    private Optional<Instant> reminderOf(LocalDate day) {
        LocalDate today = LocalDate.now(clock);
        if (day == null || day.isBefore(today) || day.minusDays(REMINDER_DAYS).isAfter(today)) {
            return Optional.empty();
        }
        return Optional.of(startOf(day.equals(today) ? today : day.minusDays(REMINDER_DAYS)));
    }

    /** Un avis qui répond à plusieurs recherches n'est annoncé que pour la première. */
    private void addMatches(Feed feed, UUID userId, Set<UUID> known, Set<NoticeType> muted) {
        for (SavedSearch search : searches.findByUserIdAndAlertSinceNotNullOrderByCreatedAt(userId)) {
            var criteria = AlertService.criteriaOf(search, muted);
            if (criteria.isEmpty()) {
                continue;
            }
            List<PublicNoticeSummary> found = notices.publishedSince(
                    criteria.get(), feed.latest(search.getCreatedAt()), known, NOTICES_PER_SEARCH).getContent();
            byDay(found).forEach(sameDay -> feed.addNew(sameDay, SavedSearchResponse.of(search), null));
            found.forEach(notice -> known.add(notice.id()));
        }
    }

    private void addFollowed(Feed feed, UUID userId, Set<UUID> known, Set<NoticeType> muted) {
        List<DatedSearch> followed = organizations.followedSince(userId).entrySet().stream()
                .map(entry -> new DatedSearch(NoticeSearchCriteria.ofOrganization(entry.getKey()),
                        feed.latest(entry.getValue())))
                .toList();
        Map<UUID, List<PublicNoticeSummary>> found = notices.publishedSince(followed, MAX_NOTIFICATIONS).stream()
                .filter(notice -> !known.contains(notice.id()))
                .filter(notice -> notice.type() == null || !muted.contains(notice.type()))
                .collect(Collectors.groupingBy(notice -> notice.organization().id()));
        found.values().forEach(published -> byDay(published)
                .forEach(sameDay -> feed.addNew(sameDay, null, sameDay.getFirst().organization())));
    }

    private void addAccount(Feed feed, UUID userId) {
        users.unverifiedCandidateSince(userId).ifPresent(since -> feed.add(Type.ADRESSE_A_VERIFIER, since, null));
        deposits.lastRefusal(userId).filter(at -> at.isAfter(feed.oldest()))
                .ifPresent(at -> feed.add(Type.DEPOT_REFUSE, at, null));
        premium.latest(userId).ifPresent(period -> {
            Instant now = clock.instant();
            Instant reminder = period.until().minus(Duration.ofDays(REMINDER_DAYS));
            feed.addPremium(Type.PREMIUM_ACTIF, period.openedAt(), period.until());
            if (!period.until().isAfter(now)) {
                feed.addPremium(Type.PREMIUM_FINI, period.until(), period.until());
            } else if (!reminder.isAfter(now)) {
                feed.addPremium(Type.PREMIUM_BIENTOT_FINI, reminder, period.until());
            }
        });
    }

    private static Collection<List<PublicNoticeSummary>> byDay(List<PublicNoticeSummary> found) {
        return found.stream()
                .collect(Collectors.groupingBy(notice -> LocalDate.ofInstant(notice.publishedAt(), ZoneOffset.UTC)))
                .values();
    }

    private static Instant startOf(LocalDate day) {
        return day.atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    /** @param oldest rien de plus ancien n'est annoncé, sauf ce qui demande encore une action */
    private record Feed(Instant seen, Instant oldest, List<CandidateNotification> entries) {

        Feed(Instant seen, Instant oldest) {
            this(seen, oldest, new ArrayList<>());
        }

        Instant latest(Instant date) {
            return date.isAfter(oldest) ? date : oldest;
        }

        void add(Type type, Instant at, PublicNoticeSummary notice) {
            entries.add(new CandidateNotification(type, at, isUnseen(at), notice, null, null, null, null, null));
        }

        void addApplication(Type type, Instant at, CandidacyResponse candidacy) {
            entries.add(new CandidateNotification(type, at, isUnseen(at), null, null, null, null, null,
                    new CandidateNotification.Application(candidacy.noticeId(), candidacy.title(),
                            candidacy.organizationName(), candidacy.deadline(), candidacy.interviewOn(),
                            candidacy.interviewTime())));
        }

        void addPremium(Type type, Instant at, Instant until) {
            if (at.isAfter(oldest)) {
                entries.add(new CandidateNotification(type, at, isUnseen(at), null, null, null, null, until,
                        null));
            }
        }

        /** Avis d'un même jour, les plus récents d'abord. */
        void addNew(List<PublicNoticeSummary> sameDay, SavedSearchResponse search,
                PublicOrganizationResponse organization) {
            if (sameDay.size() < GROUPED_FROM) {
                sameDay.forEach(notice -> entries.add(new CandidateNotification(Type.NOUVELLE_OFFRE,
                        notice.publishedAt(), isUnseen(notice.publishedAt()), notice, null, search, organization, null, null)));
                return;
            }
            Instant at = sameDay.getFirst().publishedAt();
            entries.add(new CandidateNotification(Type.NOUVELLES_OFFRES, at, isUnseen(at), null, sameDay.size(),
                    search, organization, null, null));
        }

        CandidateNotifications build() {
            List<CandidateNotification> latest = entries.stream()
                    .sorted(Comparator.comparing(CandidateNotification::at).reversed())
                    .limit(MAX_NOTIFICATIONS)
                    .toList();
            return new CandidateNotifications(latest.stream().filter(CandidateNotification::unseen).count(), latest);
        }

        private boolean isUnseen(Instant at) {
            return seen == null || at.isAfter(seen);
        }
    }
}
