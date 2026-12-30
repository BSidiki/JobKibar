package bf.jobkibar.collection.application;

import bf.jobkibar.collection.application.CollectionResult.Outcome;
import bf.jobkibar.collection.application.OfferReferencesResponse.Match;
import bf.jobkibar.collection.application.OfferReferencesResponse.NewSource;
import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.common.security.CollectorProperties;
import bf.jobkibar.recruitment.application.CollectedNotice;
import bf.jobkibar.recruitment.application.KnownOffer;
import bf.jobkibar.recruitment.application.NoticeAdministrationService;
import bf.jobkibar.recruitment.application.NoticeRequest;
import bf.jobkibar.reference.application.OrganizationRequest;
import bf.jobkibar.reference.application.OrganizationService;
import bf.jobkibar.reference.application.ReferenceLookup;
import bf.jobkibar.reference.application.SourceRequest;
import bf.jobkibar.reference.application.SourceService;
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
    private final OrganizationService organizations;
    private final SourceService sources;
    private final CollectorProperties properties;

    CollectionService(ReferenceLookup references, NoticeAdministrationService notices,
            OrganizationService organizations, SourceService sources, CollectorProperties properties) {
        this.references = references;
        this.notices = notices;
        this.organizations = organizations;
        this.sources = sources;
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

    /** Rapproche l'organisme et le site d'une offre des fiches existantes. N'enregistre rien. */
    public OfferReferencesResponse references(String organizationName, String countryCode, String sourceUrl) {
        Country country = references.countryByCode(countryCode);
        CitedOrganization cited = StringUtils.hasText(organizationName) ? CitedOrganization.of(organizationName) : null;
        Optional<Organization> organization = organizationCited(organizationName, cited, country);
        List<Source> sources = sourcesOf(sourceUrl);
        return new OfferReferencesResponse(
                organization.map(Match::of).orElse(null),
                cited == null || organization.isPresent() ? List.of()
                        : references.organizationsLike(cited.name(), cited.acronym()).stream().map(Match::of).toList(),
                organization.isPresent() ? null : cited,
                sources.size() == 1 ? Match.of(sources.getFirst()) : null,
                sources.isEmpty() ? newSource(sourceUrl) : null);
    }

    /**
     * Offre d'une liste relue puis importée par un administrateur : la source n'a pas à être ouverte au collecteur.
     * L'organisme et la source sont rattachés s'ils sont reconnus, créés si l'administrateur l'a demandé, ou restent
     * à choisir. Une offre déjà en brouillon est complétée de ceux qui lui manquent, sans rien remplacer.
     */
    @Transactional
    public CollectionResult importOffer(ImportedOfferRequest offer, UUID actorId) {
        Country country = references.countryByCode(offer.countryCode());
        Category category = references.categoryByCode(offer.categoryCode());
        Optional<KnownOffer> known = notices.knownOffer(offer.sourceUrl());
        if (known.isPresent()) {
            KnownOffer notice = known.get();
            boolean completed = (notice.lacksOrganization() || notice.lacksSource())
                    && notices.completeReferences(notice.id(),
                            notice.lacksOrganization() ? organizationFor(offer, country, actorId) : null,
                            notice.lacksSource() ? sourceFor(offer, actorId) : null, actorId);
            return new CollectionResult(completed ? Outcome.COMPLETED : Outcome.ALREADY_KNOWN,
                    notice.id(), notice.title());
        }
        CollectedNotice notice = notices.importOffer(new NoticeRequest(
                offer.title(), offer.description(), offer.language(), organizationFor(offer, country, actorId),
                country == null ? null : country.getId(), category == null ? null : category.getId(),
                sourceFor(offer, actorId), offer.sourceUrl(), offer.publicationDate(),
                offer.type(), offer.deadline(), offer.positionCount(), offer.educationLevel(), offer.locality(),
                offer.applicationUrl(), null),
                offer.organizationName(), offer.comment(), actorId);
        return new CollectionResult(notice.created() ? Outcome.CREATED : Outcome.ALREADY_KNOWN,
                notice.id(), notice.title());
    }

    /** Null si l'organisme reste à choisir. Un organisme créé n'a ni pays ni secteur : la liste ne les donne pas. */
    private UUID organizationFor(ImportedOfferRequest offer, Country country, UUID actorId) {
        if (offer.organizationId() != null) {
            return offer.organizationId();
        }
        if (!StringUtils.hasText(offer.organizationName())) {
            return null;
        }
        CitedOrganization cited = CitedOrganization.of(offer.organizationName());
        Optional<Organization> existing = organizationCited(offer.organizationName(), cited, country);
        if (existing.isPresent() || !Boolean.TRUE.equals(offer.createOrganization())) {
            return existing.map(Organization::getId).orElse(null);
        }
        return organizations.create(
                new OrganizationRequest(cited.name(), cited.acronym(), null, null, null, true), actorId).id();
    }

    /** Null si la source reste à choisir. Une source créée ici n'est jamais ouverte au collecteur. */
    private UUID sourceFor(ImportedOfferRequest offer, UUID actorId) {
        List<Source> existing = sourcesOf(offer.sourceUrl());
        if (existing.size() == 1) {
            return existing.getFirst().getId();
        }
        if (!existing.isEmpty() || !Boolean.TRUE.equals(offer.createSource())) {
            return null;
        }
        NewSource created = newSource(offer.sourceUrl());
        return sources.create(
                new SourceRequest(created.name(), created.url(), null, null, false, true), actorId).id();
    }

    /** Le nom complet d'abord, puis sans la précision entre parenthèses. */
    private Optional<Organization> organizationCited(String text, CitedOrganization cited, Country country) {
        return cited == null ? Optional.empty() : references.organizationNamed(text, country)
                .or(() -> references.organizationNamed(cited.name(), country));
    }

    private List<Source> sourcesOf(String address) {
        return references.activeSources().stream().filter(source -> isOnSite(address, source.getUrl())).toList();
    }

    private static NewSource newSource(String address) {
        URI uri = URI.create(address);
        return new NewSource(host(address), uri.getScheme().toLowerCase(Locale.ROOT) + "://"
                + uri.getAuthority().toLowerCase(Locale.ROOT));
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
