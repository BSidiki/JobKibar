package bf.jobkibar.subscription.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.payment.application.DepositAccountService;
import bf.jobkibar.payment.application.DepositOption;
import bf.jobkibar.payment.application.PaymentService;
import bf.jobkibar.payment.domain.PaymentMethod;
import bf.jobkibar.subscription.application.PlanResponse;
import bf.jobkibar.subscription.application.PlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/premium")
@Tag(name = "Premium")
public class PublicPlanController {

    private final PlanService service;
    private final PaymentService payments;
    private final DepositAccountService deposits;

    public PublicPlanController(PlanService service, PaymentService payments,
            DepositAccountService deposits) {
        this.service = service;
        this.payments = payments;
        this.deposits = deposits;
    }

    @GetMapping("/plans")
    @Operation(summary = "Formules en vente", description = "Vide tant que le paiement n'est pas ouvert.")
    public PageResponse<PlanResponse> list(
            @ParameterObject @PageableDefault(size = 20, sort = "durationDays") Pageable pageable) {
        return PageResponse.of(service.onSale(pageable));
    }

    @GetMapping("/payment-methods")
    @Operation(summary = "Moyens de paiement en ligne", description = "Vide si aucun prestataire n'est branché.")
    public List<PaymentMethod> paymentMethods() {
        return payments.methods();
    }

    @GetMapping("/deposits")
    @Operation(summary = "Dépôts possibles, par pays et par opérateur",
            description = "Le numéro n'est donné qu'une fois l'achat commencé. Vide si aucun numéro n'est réglé.")
    public List<DepositOption> deposits() {
        return deposits.options();
    }
}
