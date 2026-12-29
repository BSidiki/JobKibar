package bf.jobkibar.reference.application;

import static bf.jobkibar.common.persistence.CommonSpecifications.containsText;
import static bf.jobkibar.common.persistence.CommonSpecifications.hasReference;
import static bf.jobkibar.common.persistence.CommonSpecifications.hasValue;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.infrastructure.CountryRepository;
import bf.jobkibar.reference.infrastructure.OrganizationRepository;
import java.util.LinkedHashMap;
import java.util.Map;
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
    private final AuditTrail audit;

    OrganizationService(OrganizationRepository organizations, CountryRepository countries, AuditTrail audit) {
        this.organizations = organizations;
        this.countries = countries;
        this.audit = audit;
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
    public OrganizationResponse create(OrganizationRequest request, UUID actorId) {
        Country country = findCountry(request.countryId());
        requireUnique(request, null);
        Organization created = organizations.saveAndFlush(new Organization(
                request.name(), request.acronym(), country, request.websiteUrl(), request.sector(), request.active()));
        audit.created(AuditSubject.ORGANIZATION, created.getId(), created.getName(), valuesOf(created), actorId);
        return OrganizationResponse.of(created);
    }

    @Transactional
    public OrganizationResponse update(UUID id, OrganizationRequest request, UUID actorId) {
        Organization organization = find(id);
        Country country = findCountry(request.countryId());
        requireUnique(request, id);
        Map<String, String> before = valuesOf(organization);
        organization.update(request.name(), request.acronym(), country, request.websiteUrl(), request.sector(),
                request.active());
        organizations.saveAndFlush(organization);
        audit.updated(AuditSubject.ORGANIZATION, id, organization.getName(), before, valuesOf(organization), actorId);
        return OrganizationResponse.of(organization);
    }

    /** Valeurs suivies par le journal, par libellé. */
    private static Map<String, String> valuesOf(Organization organization) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Nom", organization.getName());
        values.put("Sigle", organization.getAcronym());
        values.put("Pays", organization.getCountry() == null ? null : organization.getCountry().getNameFr());
        values.put("Site web", organization.getWebsiteUrl());
        values.put("Secteur", organization.getSector() == null ? null : organization.getSector().name());
        values.put("Actif", organization.isActive() ? "oui" : "non");
        return values;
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
