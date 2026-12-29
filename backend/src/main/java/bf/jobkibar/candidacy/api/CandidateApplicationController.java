package bf.jobkibar.candidacy.api;

import bf.jobkibar.candidacy.application.CandidacyRequest;
import bf.jobkibar.candidacy.application.CandidacyService;
import bf.jobkibar.candidacy.application.CandidacyService.Candidacies;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/candidate/applications")
@PreAuthorize(Roles.IS_CANDIDATE)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Candidat : suivi des candidatures")
public class CandidateApplicationController {

    private final CandidacyService service;

    public CandidateApplicationController(CandidacyService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister ses candidatures", description = "Lisibles aussi après la fin de l'abonnement.")
    public Candidacies list(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.list(candidate(token));
    }

    @PutMapping("/{noticeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Suivre une candidature ou changer son étape", description = "Réservé aux abonnés Premium.")
    public void save(@PathVariable UUID noticeId, @Valid @RequestBody CandidacyRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.save(candidate(token), noticeId, request);
    }

    @DeleteMapping("/{noticeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Ne plus suivre une candidature", description = "Sans effet si elle n'est pas suivie.")
    public void remove(@PathVariable UUID noticeId, @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.remove(candidate(token), noticeId);
    }

    private static UUID candidate(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
