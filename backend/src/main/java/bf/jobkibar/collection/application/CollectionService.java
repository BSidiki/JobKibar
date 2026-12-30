package bf.jobkibar.collection.application;

import bf.jobkibar.collection.application.CollectionResult.Outcome;
import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.common.security.CollectorProperties;
import bf.jobkibar.recruitment.application.CollectedNotice;
import bf.jobkibar.recruitment.application.NoticeAdministrationService;
import bf.jobkibar.recruitment.application.NoticeRequest;
import bf.jobkibar.reference.application.ReferenceLookup;
import bf.jobkibar.reference.domain.Category;
import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.Source;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Reçoit les offres du collecteur, ou d'une liste importée par un administrateur. Ne dépose que des brouillons. */
@Service
@Transactional(readOnly = true)
public class CollectionService {

    private static final Duration LIMIT_PERIOD = Duration.ofHours(24);

    private final ReferenceLookup references;
    private final NoticeAdministrationService notices;
    private final CollectorProperties properties;

    CollectionService(ReferenceLookup references, NoticeAdministrationService notices,
            CollectorProperties properties) {
        this.references = references;
        this.notices = notices;
        this.properties = properties;
    }

    public Page<CollectionSourceResponse> sources(Pageable pageable) {
        return references.collectableSources(SortRules.restrict(pageable, Set.of("name")))
                .map(CollectionSourceResponse::of);
    }

    @Transactional
    public CollectionResult deposit(CollectedOfferRequest offer) {
        Source source = references.collectableSource(offer.sourceId());
        if (!isOnSite(offer.sourceUrl(), source.getUrl())) {
            throw ApiException.invalid(List.of(new FieldViolation("sourceUrl", "OutsideSource",
                    "Cette adresse n'appartient pas au site de la source.")));
        }
        Country country = references.countryByCode(offer.countryCode());
        Category category = references.categoryByCode(offer.categoryCode());
        UUID organizationId = StringUtils.hasText(offer.organizationName())
                ? references.organizationNamed(offer.organizationName(), country).map(Organization::getId).orElse(null)
                : null;
        CollectedNotice notice = notices.collect(new NoticeRequest(
                offer.title(), offer.description(), offer.language(), organizationId,
                country == null ? null : country.getId(), category == null ? null : category.getId(),
                source.getId(), offer.sourceUrl(), offer.publicationDate(), offer.type(), offer.deadline(),
                offer.positionCount(), offer.educationLevel(), offer.locality(), offer.applicationUrl(), null),
                offer.reference(), offer.organizationName());
        // Contrôlé après l'enregistrement, que l'exception annule : une offre déjà connue n'est jamais refusée.
        if (notice.created() && notices.countCollectedWithin(LIMIT_PERIOD) > properties.dailyLimit()) {
            throw ApiException.tooManyRequests("La limite de " + properties.dailyLimit()
                    + " brouillons collectés en 24 heures est atteinte.", Duration.ofHours(1));
        }
        return new CollectionResult(notice.created() ? Outcome.CREATED : Outcome.ALREADY_KNOWN,
                notice.id(), notice.title());
    }

    /**
     * Offre d'une liste relue puis importée par un administrateur : la source n'a pas à être ouverte au collecteur.
     * Elle est rattachée si une seule source active correspond à l'adresse, sinon elle reste à choisir.
     */
    @Transactional
    public CollectionResult importOffer(ImportedOfferRequest offer, UUID actorId) {
        Country country = references.countryByCode(offer.countryCode());
        Category category = references.categoryByCode(offer.categoryCode());
        List<Source> sources = references.activeSources().stream()
                .filter(source -> isOnSite(offer.sourceUrl(), source.getUrl())).toList();
        CollectedNotice notice = notices.importOffer(new NoticeRequest(
                offer.title(), offer.description(), offer.language(),
                organizationCited(offer.organizationName(), country).map(Organization::getId).orElse(null),
                country == null ? null : country.getId(), category == null ? null : category.getId(),
                sources.size() == 1 ? sources.getFirst().getId() : null, offer.sourceUrl(), offer.publicationDate(),
                offer.type(), offer.deadline(), offer.positionCount(), offer.educationLevel(), offer.locality(),
                offer.applicationUrl(), null),
                offer.organizationName(), offer.comment(), actorId);
        return new CollectionResult(notice.created() ? Outcome.CREATED : Outcome.ALREADY_KNOWN,
                notice.id(), notice.title());
    }

    /** Une liste ajoute souvent une précision, comme « ALIMA (ONG médicale) » : le nom est aussi cherché sans elle. */
    private Optional<Organization> organizationCited(String name, Country country) {
        if (!StringUtils.hasText(name)) {
            return Optional.empty();
        }
        String shortName = name.strip().replaceFirst("\\s*\\([^()]*\\)$", "");
        return references.organizationNamed(name, country)
                .or(() -> shortName.isEmpty() ? Optional.empty() : references.organizationNamed(shortName, country));
    }

    /** Même domaine que la source, ou l'un de ses sous-domaines : l'autorisation ne vaut que pour ce site. */
    private static boolean isOnSite(String address, String sourceAddress) {
        String host = host(address);
        String site = host(sourceAddress);
        return host.equals(site) || host.endsWith("." + site);
    }

    private static String host(String address) {
        String host = URI.create(address).getHost().toLowerCase(Locale.ROOT);
        return host.startsWith("www.") ? host.substring(4) : host;
    }
}
