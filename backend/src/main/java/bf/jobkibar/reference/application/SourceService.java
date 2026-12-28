package bf.jobkibar.reference.application;

import static bf.jobkibar.reference.infrastructure.ReferenceSpecifications.containsText;
import static bf.jobkibar.reference.infrastructure.ReferenceSpecifications.hasReference;
import static bf.jobkibar.reference.infrastructure.ReferenceSpecifications.hasValue;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.Source;
import bf.jobkibar.reference.infrastructure.CountryRepository;
import bf.jobkibar.reference.infrastructure.OrganizationRepository;
import bf.jobkibar.reference.infrastructure.SourceRepository;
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

    SourceService(SourceRepository sources, CountryRepository countries, OrganizationRepository organizations) {
        this.sources = sources;
        this.countries = countries;
        this.organizations = organizations;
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
    public SourceResponse create(SourceRequest request) {
        Country country = findCountry(request.countryId());
        Organization organization = findOrganization(request.organizationId());
        requireUnique(request.url(), null);
        return SourceResponse.of(sources.saveAndFlush(new Source(request.name(), request.url(), country, organization,
                request.collectionAuthorized(), request.active())));
    }

    @Transactional
    public SourceResponse update(UUID id, SourceRequest request) {
        Source source = find(id);
        Country country = findCountry(request.countryId());
        Organization organization = findOrganization(request.organizationId());
        requireUnique(request.url(), id);
        source.update(request.name(), request.url(), country, organization,
                request.collectionAuthorized(), request.active());
        return SourceResponse.of(sources.saveAndFlush(source));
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
