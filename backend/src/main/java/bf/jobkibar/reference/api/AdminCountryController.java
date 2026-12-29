package bf.jobkibar.reference.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.reference.application.CountryCreateRequest;
import bf.jobkibar.reference.application.CountryResponse;
import bf.jobkibar.reference.application.CountryService;
import bf.jobkibar.reference.application.CountryUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/countries")
@PreAuthorize(Roles.CAN_MANAGE_RECRUITMENT)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : pays")
public class AdminCountryController {

    private final CountryService service;

    public AdminCountryController(CountryService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister")
    public PageResponse<CountryResponse> list(
            @ParameterObject @PageableDefault(size = 20, sort = "nameFr") Pageable pageable) {
        return PageResponse.of(service.list(pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter")
    public CountryResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @PreAuthorize(Roles.IS_SUPER_ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer")
    public CountryResponse create(@Valid @RequestBody CountryCreateRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.create(request, actor(token));
    }

    @PutMapping("/{id}")
    @PreAuthorize(Roles.IS_SUPER_ADMIN)
    @Operation(summary = "Modifier",
            description = "Mettre active à false pour retirer l'élément sans le supprimer.")
    public CountryResponse update(@PathVariable UUID id, @Valid @RequestBody CountryUpdateRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.update(id, request, actor(token));
    }

    private static UUID actor(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
