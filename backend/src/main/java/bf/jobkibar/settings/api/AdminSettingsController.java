package bf.jobkibar.settings.api;

import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.settings.application.PlatformSettingsService;
import bf.jobkibar.settings.application.SettingsRequest;
import bf.jobkibar.settings.application.SettingsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/settings")
@PreAuthorize(Roles.IS_SUPER_ADMIN)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : paramètres")
public class AdminSettingsController {

    private final PlatformSettingsService service;

    public AdminSettingsController(PlatformSettingsService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Consulter les paramètres généraux")
    public SettingsResponse get() {
        return service.get();
    }

    @PutMapping
    @Operation(summary = "Modifier les paramètres généraux", description = "S'applique dès la requête suivante.")
    public SettingsResponse update(@Valid @RequestBody SettingsRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.update(request, UUID.fromString(token.getSubject()));
    }
}
