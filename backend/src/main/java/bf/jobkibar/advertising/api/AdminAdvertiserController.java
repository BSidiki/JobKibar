package bf.jobkibar.advertising.api;

import bf.jobkibar.advertising.application.AdvertiserRequest;
import bf.jobkibar.advertising.application.AdvertiserResponse;
import bf.jobkibar.advertising.application.AdvertiserService;
import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/advertisers")
@PreAuthorize(Roles.CAN_MANAGE_ADVERTISING)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : annonceurs")
public class AdminAdvertiserController {

    private final AdvertiserService service;

    public AdminAdvertiserController(AdvertiserService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister")
    public PageResponse<AdvertiserResponse> list(@RequestParam(required = false) String q,
            @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return PageResponse.of(service.search(q, pageable));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer", description = "Le nom est montré au public avec chaque publicité.")
    public AdvertiserResponse create(@Valid @RequestBody AdvertiserRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.create(request, actor(token));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier")
    public AdvertiserResponse update(@PathVariable UUID id, @Valid @RequestBody AdvertiserRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.update(id, request, actor(token));
    }

    private static UUID actor(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
