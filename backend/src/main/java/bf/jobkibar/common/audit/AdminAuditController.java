package bf.jobkibar.common.audit;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/audit-log")
@PreAuthorize(Roles.IS_SUPER_ADMIN)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : journal")
public class AdminAuditController {

    private final AuditLogService service;

    public AdminAuditController(AuditLogService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Consulter le journal des actions",
            description = "Avis, signalements, référentiels, comptes et connexions des administrateurs.")
    public PageResponse<AuditLogResponse> search(
            @Parameter(description = "Fragment de l'élément, du détail ou du nom de l'auteur")
            @RequestParam(required = false) String q,
            @RequestParam(required = false) List<AuditSubject> type,
            @Parameter(description = "Auteur de l'action") @RequestParam(required = false) UUID actorId,
            @Parameter(description = "Premier jour inclus, en UTC") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Dernier jour inclus, en UTC") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.of(service.search(q, type, actorId, from, to, pageable));
    }
}
