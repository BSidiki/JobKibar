package bf.jobkibar.subscription.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.subscription.application.PlanRequest;
import bf.jobkibar.subscription.application.PlanResponse;
import bf.jobkibar.subscription.application.PlanService;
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
@RequestMapping("/api/v1/admin/premium/plans")
@PreAuthorize(Roles.CAN_MANAGE_PREMIUM)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : formules Premium")
public class AdminPlanController {

    private final PlanService service;

    public AdminPlanController(PlanService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister")
    public PageResponse<PlanResponse> list(
            @ParameterObject @PageableDefault(size = 20, sort = "durationDays") Pageable pageable) {
        return PageResponse.of(service.list(pageable));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer", description = "Prix entier, en francs CFA.")
    public PlanResponse create(@Valid @RequestBody PlanRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.create(request, actor(token));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier",
            description = "Mettre active à false pour retirer la formule de la vente. Les achats faits ne changent pas.")
    public PlanResponse update(@PathVariable UUID id, @Valid @RequestBody PlanRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.update(id, request, actor(token));
    }

    private static UUID actor(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
