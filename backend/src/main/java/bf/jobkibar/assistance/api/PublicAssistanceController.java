package bf.jobkibar.assistance.api;

import bf.jobkibar.assistance.application.AssistanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/assistance")
@Tag(name = "Public : aide à la rédaction")
public class PublicAssistanceController {

    private final AssistanceService service;

    public PublicAssistanceController(AssistanceService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Aides à présenter avec Premium", description = "Tant qu'aucun prestataire n'est configuré, ni "
            + "l'application ni la page d'achat ne doivent en parler.")
    public Offer offer() {
        return new Offer(service.isOffered(), service.isOffered(), service.isOffered());
    }

    public record Offer(boolean letters, boolean cv, boolean interviews) {
    }
}
