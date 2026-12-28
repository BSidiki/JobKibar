package bf.jobkibar.collection.api;

import bf.jobkibar.collection.application.CollectedOfferRequest;
import bf.jobkibar.collection.application.CollectionResult;
import bf.jobkibar.collection.application.CollectionResult.Outcome;
import bf.jobkibar.collection.application.CollectionService;
import bf.jobkibar.collection.application.CollectionSourceResponse;
import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.common.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Réservé au collecteur externe : l'accès est contrôlé par {@code SecurityConfig#collectionChain}. */
@RestController
@RequestMapping("/api/v1/collection")
@SecurityRequirement(name = OpenApiConfig.COLLECTOR_KEY)
@Tag(name = "Collecte assistée")
public class CollectionController {

    private final CollectionService service;

    public CollectionController(CollectionService service) {
        this.service = service;
    }

    @GetMapping("/sources")
    @Operation(summary = "Lister les sources autorisées",
            description = "Les seules que le collecteur a le droit de consulter.")
    public PageResponse<CollectionSourceResponse> sources(
            @ParameterObject @PageableDefault(size = 100, sort = "name") Pageable pageable) {
        return PageResponse.of(service.sources(pageable));
    }

    @PostMapping("/notices")
    @Operation(summary = "Déposer une offre en brouillon",
            description = "201 si un brouillon est créé, 200 si l'offre est déjà connue. Renvoyer la même offre est sans effet.")
    public ResponseEntity<CollectionResult> deposit(@Valid @RequestBody CollectedOfferRequest offer) {
        CollectionResult result = service.deposit(offer);
        return ResponseEntity.status(result.outcome() == Outcome.CREATED ? HttpStatus.CREATED : HttpStatus.OK)
                .body(result);
    }
}
