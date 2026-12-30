package bf.jobkibar.payment.api;

import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.payment.application.DepositAccountRequest;
import bf.jobkibar.payment.application.DepositAccountResponse;
import bf.jobkibar.payment.application.DepositAccountService;
import bf.jobkibar.payment.application.DepositRefusalRequest;
import bf.jobkibar.payment.application.DepositService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/premium")
@PreAuthorize(Roles.CAN_MANAGE_PREMIUM)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : dépôts Mobile Money")
public class AdminDepositController {

    private final DepositService deposits;
    private final DepositAccountService accounts;

    public AdminDepositController(DepositService deposits, DepositAccountService accounts) {
        this.deposits = deposits;
        this.accounts = accounts;
    }

    @PostMapping("/deposits/{id}/validation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Valider un dépôt retrouvé sur le relevé de l'opérateur", description = "Ouvre Premium aussitôt.")
    public void validate(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        deposits.validate(id, actor(token));
    }

    @PostMapping("/deposits/{id}/refusal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Refuser un dépôt", description = "Le motif est montré à l'acheteur, qui peut corriger sa déclaration.")
    public void refuse(@PathVariable UUID id, @Valid @RequestBody DepositRefusalRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        deposits.refuse(id, request.reason(), actor(token));
    }

    @GetMapping("/deposits/{id}/proof")
    @Operation(summary = "Voir la capture jointe", description = "Effacée dès que le dépôt est validé ou refusé.")
    public ResponseEntity<byte[]> proof(@PathVariable UUID id) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff").body(deposits.proof(id));
    }

    @GetMapping("/deposit-accounts")
    @Operation(summary = "Lister les numéros de dépôt")
    public List<DepositAccountResponse> accounts() {
        return accounts.list();
    }

    /** Changer un numéro détourne l'argent reçu : réservé au SUPER_ADMIN. */
    @PostMapping("/deposit-accounts")
    @PreAuthorize(Roles.IS_SUPER_ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter un numéro de dépôt")
    public DepositAccountResponse create(@Valid @RequestBody DepositAccountRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return accounts.create(request, actor(token));
    }

    @PutMapping("/deposit-accounts/{id}")
    @PreAuthorize(Roles.IS_SUPER_ADMIN)
    @Operation(summary = "Modifier un numéro de dépôt",
            description = "Mettre active à false pour le retirer. Les demandes déjà commencées gardent leur numéro.")
    public DepositAccountResponse update(@PathVariable UUID id, @Valid @RequestBody DepositAccountRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return accounts.update(id, request, actor(token));
    }

    private static UUID actor(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
