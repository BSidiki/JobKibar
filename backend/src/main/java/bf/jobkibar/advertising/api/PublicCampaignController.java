package bf.jobkibar.advertising.api;

import bf.jobkibar.advertising.application.CampaignDeliveryService;
import bf.jobkibar.advertising.application.CampaignSelection;
import bf.jobkibar.advertising.domain.Placement;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Une personne connectée passe par {@link CandidateCampaignController}, qui reconnaît les abonnés Premium. */
@RestController
@RequestMapping("/api/v1/public/campaigns")
@Tag(name = "Publicités")
public class PublicCampaignController {

    private final CampaignDeliveryService service;

    public PublicCampaignController(CampaignDeliveryService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Publicités à afficher sans compte",
            description = "Cinq au plus, dans un ordre tiré au sort. Sans pays : tous. "
                    + "À présenter comme « Publicité ».")
    public CampaignSelection select(@RequestParam Placement placement,
            @RequestParam(required = false) Set<String> country) {
        return service.select(placement, country);
    }

    @GetMapping("/{id}/images/{imageId}")
    @Operation(summary = "Image d'une campagne en cours")
    public ResponseEntity<InputStreamResource> image(@PathVariable UUID id, @PathVariable UUID imageId) {
        return ImageHttpResponse.of(service.openImage(id, imageId),
                CacheControl.maxAge(Duration.ofDays(30)).cachePublic());
    }

    @PostMapping("/{id}/views")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Compter un affichage", description = "Aucune donnée sur la personne n'est enregistrée.")
    public void view(@PathVariable UUID id) {
        service.countView(id);
    }

    @PostMapping("/{id}/clicks")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Compter une ouverture du lien")
    public void click(@PathVariable UUID id) {
        service.countClick(id);
    }
}
