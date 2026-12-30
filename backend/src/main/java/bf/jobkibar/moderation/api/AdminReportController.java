package bf.jobkibar.moderation.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.moderation.application.ReportHandlingRequest;
import bf.jobkibar.moderation.application.ReportResponse;
import bf.jobkibar.moderation.application.ReportService;
import bf.jobkibar.moderation.domain.ReportReason;
import bf.jobkibar.moderation.domain.ReportStatus;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/reports")
@PreAuthorize(Roles.CAN_MANAGE_RECRUITMENT)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : signalements")
public class AdminReportController {

    private final ReportService service;

    public AdminReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister et filtrer les signalements des visiteurs")
    public PageResponse<ReportResponse> list(
            @Parameter(description = "Fragment du titre de l'avis ou du message") @RequestParam(required = false) String q,
            @RequestParam(required = false) List<ReportStatus> status,
            @RequestParam(required = false) List<ReportReason> reason,
            @RequestParam(required = false) UUID noticeId,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.of(service.search(q, status, reason, noticeId, pageable));
    }

    @GetMapping("/counts")
    @Operation(summary = "Nombre de signalements par état")
    public Map<ReportStatus, Long> counts() {
        return service.counts();
    }

    @PostMapping("/handling")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Traiter des signalements",
            description = "Définitif, et sans effet sur l'avis lui-même. Tous sont traités, ou aucun.")
    public void handle(@Valid @RequestBody ReportHandlingRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.handle(request, UUID.fromString(token.getSubject()));
    }
}
