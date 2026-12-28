package bf.jobkibar.reference.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.reference.application.CategoryService;
import bf.jobkibar.reference.application.CountryService;
import bf.jobkibar.reference.application.OrganizationService;
import bf.jobkibar.reference.application.PublicOrganizationResponse;
import bf.jobkibar.reference.application.PublicReferenceResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public")
@Tag(name = "Référentiels publics")
public class PublicReferenceController {

    private final CountryService countries;
    private final CategoryService categories;
    private final OrganizationService organizations;

    public PublicReferenceController(CountryService countries, CategoryService categories,
            OrganizationService organizations) {
        this.countries = countries;
        this.categories = categories;
        this.organizations = organizations;
    }

    @GetMapping("/countries")
    @Operation(summary = "Lister les pays actifs")
    public PageResponse<PublicReferenceResponse> countries(
            @ParameterObject @PageableDefault(size = 20, sort = "nameFr") Pageable pageable) {
        return PageResponse.of(countries.listPublic(pageable));
    }

    @GetMapping("/categories")
    @Operation(summary = "Lister les catégories actives")
    public PageResponse<PublicReferenceResponse> categories(
            @ParameterObject @PageableDefault(size = 20, sort = "nameFr") Pageable pageable) {
        return PageResponse.of(categories.listPublic(pageable));
    }

    @GetMapping("/organizations")
    @Operation(summary = "Rechercher un organisme actif", description = "q : fragment du nom ou du sigle.")
    public PageResponse<PublicOrganizationResponse> organizations(
            @RequestParam(required = false) String q,
            @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return PageResponse.of(organizations.searchPublic(q, pageable));
    }
}
