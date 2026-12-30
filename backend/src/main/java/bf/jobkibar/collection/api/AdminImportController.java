package bf.jobkibar.collection.api;

import bf.jobkibar.collection.application.CollectionResult;
import bf.jobkibar.collection.application.CollectionResult.Outcome;
import bf.jobkibar.collection.application.CollectionService;
import bf.jobkibar.collection.application.ImportedOfferRequest;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/collection/notices")
@PreAuthorize(Roles.CAN_MANAGE_RECRUITMENT)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : collecte et référentiels")
public class AdminImportController {

    private final CollectionService service;

    public AdminImportController(CollectionService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Importer en brouillon une offre d'une liste",
            description = "201 si un brouillon est créé, 200 si l'offre est déjà connue. Renvoyer la même offre est sans effet.")
    public ResponseEntity<CollectionResult> importOffer(@Valid @RequestBody ImportedOfferRequest offer,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        CollectionResult result = service.importOffer(offer, UUID.fromString(token.getSubject()));
        return ResponseEntity.status(result.outcome() == Outcome.CREATED ? HttpStatus.CREATED : HttpStatus.OK)
                .body(result);
    }
}
