package bf.jobkibar.reference.application;

import static bf.jobkibar.reference.infrastructure.ReferenceSpecifications.containsText;
import static bf.jobkibar.reference.infrastructure.ReferenceSpecifications.hasReference;
import static bf.jobkibar.reference.infrastructure.ReferenceSpecifications.hasValue;

import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.Source;
import bf.jobkibar.reference.infrastructure.CountryRepository;
import bf.jobkibar.reference.infrastructure.OrganizationRepository;
import bf.jobkibar.reference.infrastructure.SourceRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SourceService {

    private final SourceRepository sources;
    private final CountryRepository countries;
    private final OrganizationRepository organizations;
    private final AuditTrail audit;

    SourceService(SourceRepository sources, CountryRepository countries, OrganizationRepository organizations,
            AuditTrail audit) {
        this.sources = sources;
        this.countries = countries;
        this.organizations = organizations;
        this.audit = audit;
    }

    public Page<SourceResponse> search(
            String text, UUID countryId, UUID organizationId, Boolean active, Pageable pageable) {
        Specification<Source> filter = Specification.allOf(
                containsText(text, "name"),
                hasReference("country", countryId),
                hasReference("organization", organizationId),
                hasValue("active", active));
        return sources.findAll(filter, pageable).map(SourceResponse::of);
    }

    public SourceResponse get(UUID id) {
        return SourceResponse.of(find(id));
    }

    @Transactional
    public SourceResponse create(SourceRequest request, UUID actorId) {
        Country country = findCountry(request.countryId());
        Organization organization = findOrganization(request.organizationId());
        requireUnique(request.url(), null);
        Source created = sources.saveAndFlush(new Source(request.name(), request.url(), country, organization,
                request.collectionAuthorized(), request.active()));
        audit.created(AuditSubject.SOURCE, created.getId(), created.getName(), valuesOf(created), actorId);
        return SourceResponse.of(created);
    }

    @Transactional
    public SourceResponse update(UUID id, SourceRequest request, UUID actorId) {
        Source source = find(id);
        Country country = findCountry(request.countryId());
        Organization organization = findOrganization(request.organizationId());
        requireUnique(request.url(), id);
        Map<String, String> before = valuesOf(source);
        source.update(request.name(), request.url(), country, organization,
                request.collectionAuthorized(), request.active());
        sources.saveAndFlush(source);
        audit.updated(AuditSubject.SOURCE, id, source.getName(), before, valuesOf(source), actorId);
        return SourceResponse.of(source);
    }

    /** Valeurs suivies par le journal, par libellé. */
    private static Map<String, String> valuesOf(Source source) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Nom", source.getName());
        values.put("Adresse", source.getUrl());
        values.put("Pays", source.getCountry() == null ? null : source.getCountry().getNameFr());
        values.put("Organisme", source.getOrganization() == null ? null : source.getOrganization().getName());
        values.put("Collecte autorisée", source.isCollectionAuthorized() ? "oui" : "non");
        values.put("Actif", source.isActive() ? "oui" : "non");
        return values;
    }

    private Source find(UUID id) {
        return sources.findById(id).orElseThrow(() -> ApiException.notFound("Cette source est introuvable."));
    }

    private Country findCountry(UUID id) {
        return id == null ? null : countries.findById(id)
                .orElseThrow(() -> ApiException.unknownReference("countryId", "Ce pays n'existe pas."));
    }

    private Organization findOrganization(UUID id) {
        return id == null ? null : organizations.findById(id)
                .orElseThrow(() -> ApiException.unknownReference("organizationId", "Cet organisme n'existe pas."));
    }

    private void requireUnique(String url, UUID ignoredId) {
        sources.findByUrl(url).filter(existing -> !existing.getId().equals(ignoredId)).ifPresent(existing -> {
            throw ApiException.conflict("Une source porte déjà cette adresse.");
        });
    }
}
