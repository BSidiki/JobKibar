package bf.jobkibar.reporting.api;

import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.reporting.application.CollectionOverviewResponse;
import bf.jobkibar.reporting.application.CollectionReportService;
import bf.jobkibar.reporting.application.ReferenceUsageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/collection")
@PreAuthorize(Roles.CAN_MANAGE_RECRUITMENT)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : collecte et référentiels")
public class AdminCollectionController {

    private final CollectionReportService service;

    public AdminCollectionController(CollectionReportService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Consulter les indicateurs de la collecte et des référentiels")
    public CollectionOverviewResponse overview() {
        return service.overview();
    }

    @GetMapping("/usage")
    @Operation(summary = "Compter les avis par source, par catégorie et par secteur")
    public ReferenceUsageResponse usage() {
        return service.usage();
    }
}
