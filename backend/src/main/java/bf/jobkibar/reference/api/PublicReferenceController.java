package bf.jobkibar.reference.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.reference.application.CategoryService;
import bf.jobkibar.reference.application.CountryService;
import bf.jobkibar.reference.application.PublicReferenceResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public")
@Tag(name = "Référentiels publics")
public class PublicReferenceController {

    private final CountryService countries;
    private final CategoryService categories;

    public PublicReferenceController(CountryService countries, CategoryService categories) {
        this.countries = countries;
        this.categories = categories;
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
}
