package bf.jobkibar.subscription.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.subscription.application.PlanResponse;
import bf.jobkibar.subscription.application.PlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/premium/plans")
@Tag(name = "Premium")
public class PublicPlanController {

    private final PlanService service;

    public PublicPlanController(PlanService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Formules en vente", description = "Vide tant que le paiement n'est pas ouvert.")
    public PageResponse<PlanResponse> list(
            @ParameterObject @PageableDefault(size = 20, sort = "durationDays") Pageable pageable) {
        return PageResponse.of(service.onSale(pageable));
    }
}
