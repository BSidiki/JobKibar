package bf.jobkibar.notification.api;

import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.notification.application.CandidateNotifications;
import bf.jobkibar.notification.application.NotificationService;
import bf.jobkibar.notification.application.NotificationSettings;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/candidate/notifications")
@PreAuthorize(Roles.IS_CANDIDATE)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Candidat : notifications")
public class CandidateNotificationController {

    private final NotificationService service;

    public CandidateNotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lire ses notifications",
            description = "Nouvelles offres, rappels, corrections et abonnement, 30 jours au plus. "
                    + "« unseen » compte celles arrivées depuis la dernière ouverture.")
    public CandidateNotifications list(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.list(candidate(token));
    }

    @PostMapping("/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Marquer les notifications comme vues")
    public void markSeen(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.markSeen(candidate(token));
    }

    @GetMapping("/settings")
    @Operation(summary = "Lire ses réglages")
    public NotificationSettings settings(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.settings(candidate(token));
    }

    @PutMapping("/settings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Changer ses réglages")
    public void saveSettings(@Valid @RequestBody NotificationSettings settings,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.saveSettings(candidate(token), settings);
    }

    private static UUID candidate(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
