package bf.jobkibar.collection.api;

import bf.jobkibar.collection.application.CollectionResult;
import bf.jobkibar.collection.application.CollectionResult.Outcome;
import bf.jobkibar.collection.application.CollectionService;
import bf.jobkibar.collection.application.ImportedOfferRequest;
import bf.jobkibar.collection.application.OfferReferencesResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.common.validation.WebUrl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/collection")
@Validated
@PreAuthorize(Roles.CAN_MANAGE_RECRUITMENT)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : collecte et référentiels")
public class AdminImportController {

    private final CollectionService service;

    public AdminImportController(CollectionService service) {
        this.service = service;
    }

    @GetMapping("/references")
    @Operation(summary = "Rapprocher l'organisme et le site d'une offre des fiches existantes",
            description = "N'enregistre rien. Les fiches proches sont à comparer avant d'en créer une.")
    public OfferReferencesResponse references(
            @RequestParam(required = false) @Size(max = 200) String organizationName,
            @RequestParam(required = false) String countryCode,
            @RequestParam @Size(max = 1000) @WebUrl String sourceUrl) {
        return service.references(organizationName, countryCode, sourceUrl);
    }

    @PostMapping("/notices")
    @Operation(summary = "Importer en brouillon une offre d'une liste",
            description = "201 si un brouillon est créé, 200 si l'offre est déjà connue. "
                    + "Un brouillon déjà connu reçoit l'organisme et la source qui lui manquent.")
    public ResponseEntity<CollectionResult> importOffer(@Valid @RequestBody ImportedOfferRequest offer,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        CollectionResult result = service.importOffer(offer, UUID.fromString(token.getSubject()));
        return ResponseEntity.status(result.outcome() == Outcome.CREATED ? HttpStatus.CREATED : HttpStatus.OK)
                .body(result);
    }
}
