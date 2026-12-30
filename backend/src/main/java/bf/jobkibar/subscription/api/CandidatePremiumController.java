package bf.jobkibar.subscription.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.payment.application.DepositDeclaration;
import bf.jobkibar.subscription.application.DepositPurchaseRequest;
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
import java.io.IOException;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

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

    @PostMapping("/deposits")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Commencer l'achat d'une formule par dépôt direct",
            description = "Renvoie le numéro où déposer. Sans déclaration, la demande expire après 7 jours.")
    public PurchaseDetails deposit(@Valid @RequestBody DepositPurchaseRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.deposit(candidate(token), request);
    }

    @PostMapping(path = "/deposits/{reference}/declaration", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Déclarer un dépôt fait",
            description = "Capture facultative, en JPEG de 900 Ko au plus. Un administrateur compare ensuite la transaction au "
                    + "relevé de l'opérateur. Permet aussi de corriger une déclaration refusée.")
    public PurchaseDetails declare(@PathVariable String reference, @RequestParam String senderPhone,
            @RequestParam String transactionId, @RequestParam(required = false) MultipartFile proof,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) throws IOException {
        return service.declare(candidate(token), reference,
                new DepositDeclaration(senderPhone, transactionId, proof == null ? null : proof.getBytes()));
    }

    private static UUID candidate(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
