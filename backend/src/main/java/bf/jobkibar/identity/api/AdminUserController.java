package bf.jobkibar.identity.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.identity.application.TemporaryPasswordResponse;
import bf.jobkibar.identity.application.UserAdministrationService;
import bf.jobkibar.identity.application.UserEventResponse;
import bf.jobkibar.identity.application.UserRequest;
import bf.jobkibar.identity.application.UserResponse;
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
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize(Roles.IS_SUPER_ADMIN)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : comptes")
public class AdminUserController {

    private final UserAdministrationService service;

    public AdminUserController(UserAdministrationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister")
    public PageResponse<UserResponse> list(
            @Parameter(description = "Fragment du nom ou de l'e-mail") @RequestParam(required = false) String q,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(size = 20, sort = "fullName") Pageable pageable) {
        return PageResponse.of(service.search(q, role, active, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter")
    public UserResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "Historique du compte")
    public PageResponse<UserEventResponse> history(@PathVariable UUID id,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.of(service.history(id, pageable));
    }

    @PostMapping
    @Operation(summary = "Créer",
            description = "La réponse contient un mot de passe provisoire, qui ne sera plus jamais affiché.")
    public ResponseEntity<TemporaryPasswordResponse> create(@Valid @RequestBody UserRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return uncached(HttpStatus.CREATED, service.create(request, actor(token)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier l'e-mail, le nom et les rôles",
            description = "Un changement de rôles s'applique dès la requête suivante de la personne.")
    public UserResponse update(@PathVariable UUID id, @Valid @RequestBody UserRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.update(id, request, actor(token));
    }

    @PostMapping("/{id}/deactivate")
    @Operation(summary = "Désactiver", description = "Coupe aussitôt l'accès et ferme toutes les sessions.")
    public UserResponse deactivate(@PathVariable UUID id,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.deactivate(id, actor(token));
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "Réactiver", description = "Le mot de passe reste celui d'avant la désactivation.")
    public UserResponse reactivate(@PathVariable UUID id,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.reactivate(id, actor(token));
    }

    @PostMapping("/{id}/reset-password")
    @Operation(summary = "Remettre un mot de passe provisoire",
            description = "Ferme toutes les sessions du compte. Le mot de passe ne sera plus jamais affiché.")
    public ResponseEntity<TemporaryPasswordResponse> resetPassword(@PathVariable UUID id,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return uncached(HttpStatus.OK, service.resetPassword(id, actor(token)));
    }

    private static ResponseEntity<TemporaryPasswordResponse> uncached(
            HttpStatus status, TemporaryPasswordResponse body) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(body);
    }

    private static UUID actor(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
