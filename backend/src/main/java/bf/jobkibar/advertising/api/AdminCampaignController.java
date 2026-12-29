package bf.jobkibar.advertising.api;

import bf.jobkibar.advertising.application.CampaignActivationRequest;
import bf.jobkibar.advertising.application.CampaignAdministrationService;
import bf.jobkibar.advertising.application.CampaignDayResponse;
import bf.jobkibar.advertising.application.CampaignRequest;
import bf.jobkibar.advertising.application.CampaignResponse;
import bf.jobkibar.advertising.domain.CampaignState;
import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/campaigns")
@PreAuthorize(Roles.CAN_MANAGE_ADVERTISING)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : campagnes publicitaires")
public class AdminCampaignController {

    private final CampaignAdministrationService service;

    public AdminCampaignController(CampaignAdministrationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister", description = "q cherche dans le nom interne.")
    public PageResponse<CampaignResponse> list(@RequestParam(required = false) String q,
            @RequestParam(required = false) UUID advertiserId, @RequestParam(required = false) CampaignState state,
            @ParameterObject @PageableDefault(size = 20, sort = "startDate", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.of(service.search(q, advertiserId, state, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter")
    public CampaignResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping("/{id}/days")
    @Operation(summary = "Affichages et clics par jour",
            description = "Du plus récent au plus ancien, sans les jours où rien n'a été affiché.")
    public List<CampaignDayResponse> days(@PathVariable UUID id) {
        return service.days(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un brouillon")
    public CampaignResponse create(@Valid @RequestBody CampaignRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.create(request, actor(token));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier", description = "Une campagne en cours change aussitôt dans l'application.")
    public CampaignResponse update(@PathVariable UUID id, @Valid @RequestBody CampaignRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.update(id, request, actor(token));
    }

    @PostMapping("/{id}/activation")
    @Operation(summary = "Diffuser ou suspendre")
    public CampaignResponse setActive(@PathVariable UUID id, @Valid @RequestBody CampaignActivationRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.setActive(id, request, actor(token));
    }

    @GetMapping("/{id}/image")
    @Operation(summary = "Voir l'image")
    public ResponseEntity<InputStreamResource> image(@PathVariable UUID id) {
        return ImageHttpResponse.of(service.openImage(id), CacheControl.noStore());
    }

    @PostMapping(path = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Ajouter ou remplacer l'image",
            description = "JPEG ou PNG de 500 Ko au plus, "
                    + "de 600 à 2400 pixels de large et 1,5 à 4 fois plus large que haute.")
    public CampaignResponse setImage(@PathVariable UUID id, @RequestParam MultipartFile file,
            @RequestParam long version,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) throws IOException {
        return service.setImage(id, version, file.getBytes(), actor(token));
    }

    @DeleteMapping("/{id}/image")
    @Operation(summary = "Retirer l'image")
    public CampaignResponse removeImage(@PathVariable UUID id, @RequestParam long version,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.removeImage(id, version, actor(token));
    }

    private static UUID actor(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
