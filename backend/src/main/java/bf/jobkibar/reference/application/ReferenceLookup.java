package bf.jobkibar.reference.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.reference.domain.Category;
import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.Source;
import bf.jobkibar.reference.infrastructure.CategoryRepository;
import bf.jobkibar.reference.infrastructure.CountryRepository;
import bf.jobkibar.reference.infrastructure.OrganizationRepository;
import bf.jobkibar.reference.infrastructure.SourceRepository;
import java.util.UUID;
import java.util.function.Predicate;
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

    public Source source(UUID id, UUID currentId) {
        return find(sources, Source::isActive, id, currentId,
                "sourceId", "Cette source n'existe pas ou est désactivée.");
    }

    private static <T> T find(JpaRepository<T, UUID> repository, Predicate<T> active, UUID id, UUID currentId,
            String field, String message) {
        return id == null ? null : repository.findById(id)
                .filter(entity -> id.equals(currentId) || active.test(entity))
                .orElseThrow(() -> ApiException.unknownReference(field, message));
    }
}
