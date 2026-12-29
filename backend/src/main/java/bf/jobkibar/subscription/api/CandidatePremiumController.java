package bf.jobkibar.subscription.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.subscription.application.PremiumService;
import bf.jobkibar.subscription.application.PremiumStatusResponse;
import bf.jobkibar.subscription.application.PurchaseDetails;
import bf.jobkibar.subscription.application.PurchaseRequest;
import bf.jobkibar.subscription.application.PurchaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/candidate/premium")
@PreAuthorize(Roles.IS_CANDIDATE)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Candidat : Premium")
public class CandidatePremiumController {

    private final PremiumService service;

    public CandidatePremiumController(PremiumService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Savoir si l'on est Premium, et jusqu'à quand")
    public PremiumStatusResponse status(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.status(candidate(token));
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Commencer l'achat d'une formule",
            description = "Renvoie l'adresse de la page de paiement. Premium s'ouvre une fois le paiement vérifié auprès "
                    + "du prestataire. 503 si le paiement n'est pas ouvert.")
    public PurchaseResponse purchase(@Valid @RequestBody PurchaseRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.purchase(candidate(token), request);
    }

    @GetMapping("/payments")
    @Operation(summary = "Revoir ses paiements, du plus récent au plus ancien")
    public PageResponse<PurchaseDetails> purchases(@ParameterObject Pageable pageable,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return PageResponse.of(service.purchases(candidate(token), pageable));
    }

    @GetMapping("/payments/{reference}")
    @Operation(summary = "Suivre un de ses paiements")
    public PurchaseDetails purchase(@PathVariable String reference,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.purchase(candidate(token), reference);
    }

    private static UUID candidate(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
