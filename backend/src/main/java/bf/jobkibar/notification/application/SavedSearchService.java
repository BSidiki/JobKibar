package bf.jobkibar.notification.application;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.notification.domain.AlertRecipient;
import bf.jobkibar.notification.domain.SavedSearch;
import bf.jobkibar.notification.infrastructure.AlertRecipientRepository;
import bf.jobkibar.notification.infrastructure.SavedSearchRepository;
import bf.jobkibar.recruitment.application.PublicNoticeService;
import bf.jobkibar.recruitment.application.PublicNoticeService.DatedSearch;
import bf.jobkibar.reference.application.ReferenceLookup;
import bf.jobkibar.subscription.application.PremiumAccess;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Recherches enregistrées par un candidat. */
@Service
@Transactional(readOnly = true)
public class SavedSearchService {

    static final int MAX_SEARCHES = 10;
    static final int MAX_PREMIUM_SEARCHES = 30;
    private static final int MAX_NEWS = 20;

    private static final Set<String> SORTABLE = Set.of("createdAt", "name");

    private final SavedSearchRepository searches;
    private final AlertRecipientRepository recipients;
    private final ReferenceLookup references;
    private final PublicNoticeService notices;
    private final PremiumAccess premium;
    private final Clock clock;

    SavedSearchService(SavedSearchRepository searches, AlertRecipientRepository recipients,
            ReferenceLookup references, PublicNoticeService notices, PremiumAccess premium, Clock clock) {
        this.searches = searches;
        this.recipients = recipients;
        this.references = references;
        this.notices = notices;
        this.premium = premium;
        this.clock = clock;
    }

    public Page<SavedSearchResponse> list(UUID userId, Pageable pageable) {
        return searches.findByUserId(userId, SortRules.restrict(pageable, SORTABLE)).map(SavedSearchResponse::of);
    }

    /**
     * Avis parus depuis l'enregistrement de chaque recherche dont l'alerte est active. Indépendant des e-mails : les
     * nouveautés se lisent aussi sans adresse vérifiée.
     */
    public CandidateNews news(UUID userId) {
        Instant oldest = clock.instant().minus(AlertService.NOVELTY);
        Instant seen = recipients.findById(userId).map(AlertRecipient::getNewsSeenAt).orElse(null);
        List<SavedSearch> active = searches.findByUserIdAndAlertSinceNotNullOrderByCreatedAt(userId);
        var recent = notices.publishedSince(since(active, oldest), MAX_NEWS);
        long unseen = seen == null || !seen.isAfter(oldest)
                ? recent.getTotalElements()
                : notices.publishedSince(since(active, seen), 1).getTotalElements();
        return new CandidateNews(unseen, recent.getContent());
    }

    @Transactional
    public void markNewsSeen(UUID userId) {
        recipients.markNewsSeen(userId, clock.instant());
    }

    private static List<DatedSearch> since(List<SavedSearch> searches, Instant earliest) {
        return searches.stream()
                .map(search -> new DatedSearch(AlertService.criteriaOf(search),
                        search.getCreatedAt().isAfter(earliest) ? search.getCreatedAt() : earliest))
                .toList();
    }

    @Transactional
    public SavedSearchResponse create(UUID userId, SavedSearchRequest request) {
        List<String> countries = distinct(request.country());
        List<String> categories = distinct(request.category());
        countries.forEach(references::countryByCode);
        categories.forEach(references::categoryByCode);
        SavedSearch search = new SavedSearch(userId, request.name().strip(), clean(request.q()), countries, categories,
                distinct(request.type()), distinct(request.sector()),
                references.organization(request.organizationId(), null), clean(request.educationLevel()),
                clean(request.locality()));
        if (search.isUnrestricted()) {
            throw ApiException.invalid(List.of(
                    new FieldViolation("q", "NoCriteria", "Choisissez au moins un critère de recherche.")));
        }
        // Après la fin de l'abonnement, les recherches en trop restent, mais aucune ne s'ajoute.
        int limit = premium.isPremium(userId) ? MAX_PREMIUM_SEARCHES : MAX_SEARCHES;
        if (searches.countByUserId(userId) >= limit) {
            throw ApiException.conflict("Vous avez déjà " + limit
                    + " recherches enregistrées. Supprimez-en une avant d'en ajouter une autre.");
        }
        search.setAlert(request.alertEnabled(), clock.instant());
        register(userId, request.language());
        return SavedSearchResponse.of(searches.saveAndFlush(search));
    }

    @Transactional
    public SavedSearchResponse update(UUID userId, UUID id, SavedSearchUpdateRequest request) {
        SavedSearch search = searches.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ApiException.notFound("Cette recherche enregistrée est introuvable."));
        search.rename(request.name().strip());
        search.setAlert(request.alertEnabled(), clock.instant());
        register(userId, request.language());
        return SavedSearchResponse.of(search);
    }

    /** Sans effet si la recherche n'existe plus. */
    @Transactional
    public void remove(UUID userId, UUID id) {
        searches.remove(id, userId);
    }

    /** Coupe toutes les alertes du candidat qui a reçu cette clé par e-mail ; ses recherches restent enregistrées. */
    @Transactional
    public void unsubscribe(UUID key) {
        searches.disableAlerts(key);
    }

    private void register(UUID userId, String language) {
        recipients.register(userId, language == null ? "fr" : language);
    }

    private static <T> List<T> distinct(List<T> values) {
        return values == null ? List.of() : values.stream().distinct().toList();
    }

    private static String clean(String text) {
        return StringUtils.hasText(text) ? text.strip() : null;
    }
}
