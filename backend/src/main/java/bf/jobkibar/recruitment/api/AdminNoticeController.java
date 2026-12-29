package bf.jobkibar.recruitment.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.recruitment.application.DistinctNoticesRequest;
import bf.jobkibar.recruitment.application.DuplicatePairResponse;
import bf.jobkibar.recruitment.application.NoticeAdministrationService;
import bf.jobkibar.recruitment.application.NoticeDuplicateResponse;
import bf.jobkibar.recruitment.application.NoticeEventResponse;
import bf.jobkibar.recruitment.application.NoticeRequest;
import bf.jobkibar.recruitment.application.NoticeResponse;
import bf.jobkibar.recruitment.application.NoticeSearchCriteria;
import bf.jobkibar.recruitment.application.NoticeTransitionRequest;
import bf.jobkibar.recruitment.domain.NoticeStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
@RequestMapping("/api/v1/admin/notices")
@PreAuthorize(Roles.CAN_MANAGE_RECRUITMENT)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : avis de recrutement")
public class AdminNoticeController {

    private final NoticeAdministrationService service;

    public AdminNoticeController(NoticeAdministrationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister et filtrer, tous statuts confondus par défaut")
    public PageResponse<NoticeResponse> list(
            @ParameterObject @Valid NoticeSearchCriteria criteria,
            @RequestParam(required = false) List<NoticeStatus> status,
            @Parameter(description = "Vrai : déposés par la collecte ; faux : saisis à la main")
            @RequestParam(required = false) Boolean collected,
            @Parameter(description = "Faux : il manque une information obligatoire avant la validation")
            @RequestParam(required = false) Boolean complete,
            @ParameterObject @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.of(service.search(criteria, status, collected, complete, pageable));
    }

    @GetMapping("/counts")
    @Operation(summary = "Compter par statut", description = "Tous les statuts sont présents, à zéro s'il le faut.")
    public Map<NoticeStatus, Long> counts() {
        return service.countByStatus();
    }

    @GetMapping("/duplicates")
    @Operation(summary = "Lister les paires d'avis à comparer",
            description = "Avis ni expirés, ni archivés, ni rejetés. Les plus ressemblants d'abord.")
    public PageResponse<DuplicatePairResponse> duplicatePairs(
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return PageResponse.of(service.duplicatePairs(pageable));
    }

    @PostMapping("/duplicates/distinct")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Déclarer que deux avis sont différents",
            description = "La paire n'est plus proposée. Les avis ne changent pas.")
    public void markDistinct(@Valid @RequestBody DistinctNoticesRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.markDistinct(request, actor(token));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter")
    public NoticeResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un brouillon", description = "Seul le titre est exigé à ce stade.")
    public NoticeResponse create(@Valid @RequestBody NoticeRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.create(request, actor(token));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier", description = "Possible aux statuts BROUILLON et A_VERIFIER seulement.")
    public NoticeResponse update(@PathVariable UUID id, @Valid @RequestBody NoticeRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.update(id, request, actor(token));
    }

    @PostMapping("/{id}/transitions")
    @Operation(summary = "Changer le statut",
            description = "Les actions possibles sont dans allowedActions. REJECT et SUSPEND exigent un motif.")
    public NoticeResponse transition(@PathVariable UUID id, @Valid @RequestBody NoticeTransitionRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.transition(id, request, actor(token));
    }

    @GetMapping("/{id}/duplicates")
    @Operation(summary = "Signaler les doublons possibles",
            description = "Cinq avis au plus, tous statuts confondus, les plus ressemblants d'abord.")
    public List<NoticeDuplicateResponse> duplicates(@PathVariable UUID id) {
        return service.possibleDuplicates(id);
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "Consulter l'historique", description = "Du plus ancien au plus récent.")
    public PageResponse<NoticeEventResponse> history(@PathVariable UUID id,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return PageResponse.of(service.history(id, pageable));
    }

    private static UUID actor(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
