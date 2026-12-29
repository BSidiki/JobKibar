package bf.jobkibar.recruitment.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.recruitment.application.FavoriteOrganizationResponse;
import bf.jobkibar.recruitment.application.FavoriteOrganizationService;
import bf.jobkibar.recruitment.application.FavoriteResponse;
import bf.jobkibar.recruitment.application.FavoriteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/candidate/favorites")
@PreAuthorize(Roles.IS_CANDIDATE)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Candidat : favoris")
public class CandidateFavoriteController {

    /** Identifiants des avis et des organismes favoris, du plus récemment ajouté au plus ancien. */
    public record FavoriteIds(List<UUID> noticeIds, List<UUID> organizationIds) {
    }

    private final FavoriteService service;
    private final FavoriteOrganizationService organizations;

    public CandidateFavoriteController(FavoriteService service, FavoriteOrganizationService organizations) {
        this.service = service;
        this.organizations = organizations;
    }

    @GetMapping
    @Operation(summary = "Lister ses favoris", description = "Les avis expirés ou retirés restent dans la liste.")
    public PageResponse<FavoriteResponse> list(
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return PageResponse.of(service.list(candidate(token), pageable));
    }

    @GetMapping("/ids")
    @Operation(summary = "Identifiants de tous ses favoris", description = "Avis et organismes, pour les marquer dans l'application.")
    public FavoriteIds ids(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return new FavoriteIds(service.noticeIds(candidate(token)), organizations.organizationIds(candidate(token)));
    }

    @PutMapping("/{noticeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Ajouter un avis publié", description = "Sans effet s'il est déjà favori. 200 favoris au plus.")
    public void add(@PathVariable UUID noticeId, @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.add(candidate(token), noticeId);
    }

    @DeleteMapping("/{noticeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Retirer un avis", description = "Sans effet s'il n'est pas favori.")
    public void remove(@PathVariable UUID noticeId, @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.remove(candidate(token), noticeId);
    }

    @GetMapping("/organizations")
    @Operation(summary = "Lister ses organismes favoris")
    public PageResponse<FavoriteOrganizationResponse> organizations(
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return PageResponse.of(organizations.list(candidate(token), pageable));
    }

    @PutMapping("/organizations/{organizationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Suivre un organisme",
            description = "Ses nouveaux avis arrivent dans les notifications. 50 organismes au plus.")
    public void addOrganization(@PathVariable UUID organizationId,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        organizations.add(candidate(token), organizationId);
    }

    @DeleteMapping("/organizations/{organizationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Ne plus suivre un organisme", description = "Sans effet s'il n'est pas favori.")
    public void removeOrganization(@PathVariable UUID organizationId,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        organizations.remove(candidate(token), organizationId);
    }

    private static UUID candidate(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
