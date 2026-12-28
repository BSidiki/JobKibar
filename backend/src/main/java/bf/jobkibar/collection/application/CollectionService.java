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
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Reçoit les offres trouvées sur les sources autorisées. Ne fait que déposer des brouillons. */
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
