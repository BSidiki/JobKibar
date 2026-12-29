package bf.jobkibar.reference.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.reference.application.OrganizationRequest;
import bf.jobkibar.reference.application.OrganizationResponse;
import bf.jobkibar.reference.application.OrganizationService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/organizations")
@PreAuthorize(Roles.CAN_MANAGE_RECRUITMENT)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : organismes")
public class AdminOrganizationController {

    private final OrganizationService service;

    public AdminOrganizationController(OrganizationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister")
    public PageResponse<OrganizationResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID countryId,
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return PageResponse.of(service.search(q, countryId, active, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter")
    public OrganizationResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer")
    public OrganizationResponse create(@Valid @RequestBody OrganizationRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.create(request, actor(token));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier",
            description = "Mettre active à false pour retirer l'élément sans le supprimer.")
    public OrganizationResponse update(@PathVariable UUID id, @Valid @RequestBody OrganizationRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.update(id, request, actor(token));
    }

    private static UUID actor(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
