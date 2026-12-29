package bf.jobkibar.notification.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.notification.application.CandidateNews;
import bf.jobkibar.notification.application.SavedSearchRequest;
import bf.jobkibar.notification.application.SavedSearchResponse;
import bf.jobkibar.notification.application.SavedSearchService;
import bf.jobkibar.notification.application.SavedSearchUpdateRequest;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/candidate/saved-searches")
@PreAuthorize(Roles.IS_CANDIDATE)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Candidat : recherches enregistrées")
public class CandidateSavedSearchController {

    private final SavedSearchService service;

    public CandidateSavedSearchController(SavedSearchService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister ses recherches enregistrées")
    public PageResponse<SavedSearchResponse> list(
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return PageResponse.of(service.list(candidate(token), pageable));
    }

    @GetMapping("/news")
    @Operation(summary = "Lire les nouveaux avis qui répondent à ses alertes",
            description = "Avis parus depuis l'enregistrement de chaque recherche, 30 jours au plus. "
                    + "« unseen » compte ceux parus depuis la dernière ouverture.")
    public CandidateNews news(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.news(candidate(token));
    }

    @PostMapping("/news/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Marquer les nouveautés comme vues")
    public void markNewsSeen(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.markNewsSeen(candidate(token));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enregistrer une recherche",
            description = "Au moins un critère. 10 recherches au plus, 30 avec Premium. Les alertes ne partent qu'à une adresse vérifiée.")
    public SavedSearchResponse create(@Valid @RequestBody SavedSearchRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.create(candidate(token), request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Renommer une recherche, activer ou couper son alerte")
    public SavedSearchResponse update(@PathVariable UUID id, @Valid @RequestBody SavedSearchUpdateRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.update(candidate(token), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une recherche", description = "Sans effet si elle n'existe plus.")
    public void remove(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.remove(candidate(token), id);
    }

    private static UUID candidate(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
