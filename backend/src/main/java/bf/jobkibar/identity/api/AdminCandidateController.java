package bf.jobkibar.identity.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.identity.application.CandidateAdministrationService;
import bf.jobkibar.identity.application.CandidateCounts;
import bf.jobkibar.identity.application.CandidateResponse;
import bf.jobkibar.identity.application.CandidateSuspensionRequest;
import bf.jobkibar.identity.domain.CandidateState;
import bf.jobkibar.identity.domain.PhoneCountry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/candidates")
@PreAuthorize(Roles.IS_SUPER_ADMIN)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : candidats")
public class AdminCandidateController {

    private final CandidateAdministrationService service;

    public AdminCandidateController(CandidateAdministrationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister")
    public PageResponse<CandidateResponse> list(
            @Parameter(description = "Fragment du nom, de l'e-mail ou du téléphone")
            @RequestParam(required = false) String q,
            @RequestParam(required = false) CandidateState state,
            @Parameter(description = "D'après l'indicatif du téléphone") @RequestParam(required = false)
            PhoneCountry country,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.of(service.search(q, state, country, pageable));
    }

    @GetMapping("/counts")
    @Operation(summary = "Nombre de comptes par état")
    public CandidateCounts counts() {
        return service.counts();
    }

    @PostMapping("/{id}/suspend")
    @Operation(summary = "Suspendre", description = "Coupe aussitôt l'accès et ferme toutes les sessions.")
    public CandidateResponse suspend(@PathVariable UUID id, @Valid @RequestBody CandidateSuspensionRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.suspend(id, request, actor(token));
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "Réactiver")
    public CandidateResponse reactivate(@PathVariable UUID id,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.reactivate(id, actor(token));
    }

    private static UUID actor(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
