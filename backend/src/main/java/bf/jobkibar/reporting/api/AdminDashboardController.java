package bf.jobkibar.reporting.api;

import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.reporting.application.DashboardResponse;
import bf.jobkibar.reporting.application.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Ouvert aux trois rôles administratifs, contrôlés pour tout {@code /api/v1/admin} par SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/dashboard")
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : tableau de bord")
public class AdminDashboardController {

    private final DashboardService service;

    public AdminDashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Consulter les indicateurs", description = "Des totaux, sans donnée personnelle.")
    public DashboardResponse dashboard() {
        return service.dashboard();
    }
}
