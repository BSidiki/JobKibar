package bf.jobkibar.reference.application;

import static bf.jobkibar.reference.infrastructure.ReferenceSpecifications.containsText;
import static bf.jobkibar.reference.infrastructure.ReferenceSpecifications.hasReference;
import static bf.jobkibar.reference.infrastructure.ReferenceSpecifications.hasValue;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.infrastructure.CountryRepository;
import bf.jobkibar.reference.infrastructure.OrganizationRepository;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OrganizationService {

    private final OrganizationRepository organizations;
    private final CountryRepository countries;

    OrganizationService(OrganizationRepository organizations, CountryRepository countries) {
        this.organizations = organizations;
        this.countries = countries;
    }

    public Page<OrganizationResponse> search(String text, UUID countryId, Boolean active, Pageable pageable) {
        Specification<Organization> filter = Specification.allOf(
                containsText(text, "name", "acronym"),
                hasReference("country", countryId),
                hasValue("active", active));
        return organizations.findAll(filter, pageable).map(OrganizationResponse::of);
    }

    public Page<PublicOrganizationResponse> searchPublic(String text, Pageable pageable) {
        Specification<Organization> filter = Specification.allOf(
                containsText(text, "name", "acronym"), hasValue("active", true));
        return organizations.findAll(filter, SortRules.restrict(pageable, Set.of("name", "acronym")))
                .map(PublicOrganizationResponse::of);
    }

    public OrganizationResponse get(UUID id) {
        return OrganizationResponse.of(find(id));
    }

    @Transactional
    public OrganizationResponse create(OrganizationRequest request) {
        Country country = findCountry(request.countryId());
        requireUnique(request, null);
        return OrganizationResponse.of(organizations.saveAndFlush(new Organization(
                request.name(), request.acronym(), country, request.websiteUrl(), request.active())));
    }

    @Transactional
    public OrganizationResponse update(UUID id, OrganizationRequest request) {
        Organization organization = find(id);
        Country country = findCountry(request.countryId());
        requireUnique(request, id);
        organization.update(request.name(), request.acronym(), country, request.websiteUrl(), request.active());
        return OrganizationResponse.of(organizations.saveAndFlush(organization));
    }

    private Organization find(UUID id) {
        return organizations.findById(id)
                .orElseThrow(() -> ApiException.notFound("Cet organisme est introuvable."));
    }

    private Country findCountry(UUID id) {
        return id == null ? null : countries.findById(id)
                .orElseThrow(() -> ApiException.unknownReference("countryId", "Ce pays n'existe pas."));
    }

    private void requireUnique(OrganizationRequest request, UUID ignoredId) {
        if (organizations.existsDuplicate(request.name().strip(), request.countryId(), ignoredId)) {
            throw ApiException.conflict("Un organisme du même nom existe déjà pour ce pays.");
        }
    }
}
