package bf.jobkibar.advertising.api;

import bf.jobkibar.advertising.application.CampaignDeliveryService;
import bf.jobkibar.advertising.application.CampaignSelection;
import bf.jobkibar.advertising.domain.Placement;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/candidate/campaigns")
@PreAuthorize(Roles.IS_CANDIDATE)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Candidat : publicités")
public class CandidateCampaignController {

    private final CampaignDeliveryService service;

    public CandidateCampaignController(CampaignDeliveryService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Publicités à afficher à une personne connectée",
            description = "Vide pour un abonné Premium.")
    public CampaignSelection select(@RequestParam Placement placement,
            @RequestParam(required = false) Set<String> country,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.selectFor(UUID.fromString(token.getSubject()), placement, country);
    }
}
