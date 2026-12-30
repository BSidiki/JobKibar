package bf.jobkibar.reference.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.reference.domain.Category;
import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.Source;
import bf.jobkibar.reference.infrastructure.CategoryRepository;
import bf.jobkibar.reference.infrastructure.CountryRepository;
import bf.jobkibar.reference.infrastructure.OrganizationRepository;
import bf.jobkibar.reference.infrastructure.SourceRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Accès des autres modules aux référentiels. Un élément désactivé ne peut plus être choisi, mais reste
 * accepté là où il était déjà utilisé ({@code currentId}).
 */
@Service
@Transactional(readOnly = true)
public class ReferenceLookup {

    private final CountryRepository countries;
    private final CategoryRepository categories;
    private final OrganizationRepository organizations;
    private final SourceRepository sources;

    ReferenceLookup(CountryRepository countries, CategoryRepository categories,
            OrganizationRepository organizations, SourceRepository sources) {
        this.countries = countries;
        this.categories = categories;
        this.organizations = organizations;
        this.sources = sources;
    }

    public Country country(UUID id, UUID currentId) {
        return find(countries, Country::isActive, id, currentId, "countryId", "Ce pays n'existe pas ou est désactivé.");
    }

    public Category category(UUID id, UUID currentId) {
        return find(categories, Category::isActive, id, currentId,
                "categoryId", "Cette catégorie n'existe pas ou est désactivée.");
    }

    public Organization organization(UUID id, UUID currentId) {
        return find(organizations, Organization::isActive, id, currentId,
                "organizationId", "Cet organisme n'existe pas ou est désactivé.");
    }

    public boolean isActiveOrganization(UUID id) {
        return organizations.findById(id).filter(Organization::isActive).isPresent();
    }

    public Source source(UUID id, UUID currentId) {
        return find(sources, Source::isActive, id, currentId,
                "sourceId", "Cette source n'existe pas ou est désactivée.");
    }

    /** Sources actives sur lesquelles un administrateur a autorisé la collecte assistée. */
    public Page<Source> collectableSources(Pageable pageable) {
        return sources.findByActiveTrueAndCollectionAuthorizedTrue(pageable);
    }

    public List<Source> activeSources() {
        return sources.findByActiveTrue();
    }

    public Source collectableSource(UUID id) {
        return sources.findById(id)
                .filter(source -> source.isActive() && source.isCollectionAuthorized())
                .orElseThrow(() -> ApiException.invalid(List.of(new FieldViolation("sourceId",
                        "CollectionNotAuthorized", "La collecte n'est pas autorisée sur cette source."))));
    }

    public Country countryByCode(String code) {
        return code == null ? null : countries.findByCode(code).filter(Country::isActive)
                .orElseThrow(() -> ApiException.unknownReference(
                        "countryCode", "Ce pays n'existe pas ou est désactivé."));
    }

    public Category categoryByCode(String code) {
        return code == null ? null : categories.findByCode(code).filter(Category::isActive)
                .orElseThrow(() -> ApiException.unknownReference(
                        "categoryCode", "Cette catégorie n'existe pas ou est désactivée."));
    }

    /**
     * Organisme actif portant exactement ce nom ou ce sigle, et compatible avec le pays s'il est connu.
     * Vide en cas d'absence ou d'hésitation : c'est alors à un administrateur de choisir.
     */
    public Optional<Organization> organizationNamed(String name, Country country) {
        List<Organization> matches = organizations.findActiveNamed(name.strip()).stream()
                .filter(organization -> country == null || organization.getCountry() == null
                        || organization.getCountry().getId().equals(country.getId()))
                .toList();
        return matches.size() == 1 ? Optional.of(matches.getFirst()) : Optional.empty();
    }

    /** Organismes actifs qui sont peut-être celui-ci, cinq au plus : à proposer, jamais à rattacher d'office. */
    public List<Organization> organizationsLike(String name, String acronym) {
        return organizations.findActiveSimilar(name.strip(), acronym == null ? "" : acronym);
    }

    private static <T> T find(JpaRepository<T, UUID> repository, Predicate<T> active, UUID id, UUID currentId,
            String field, String message) {
        return id == null ? null : repository.findById(id)
                .filter(entity -> id.equals(currentId) || active.test(entity))
                .orElseThrow(() -> ApiException.unknownReference(field, message));
    }
}
