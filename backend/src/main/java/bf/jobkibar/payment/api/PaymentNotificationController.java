package bf.jobkibar.payment.api;

import bf.jobkibar.payment.application.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/payments/notifications")
@Tag(name = "Paiements")
public class PaymentNotificationController {

    private final PaymentService service;

    public PaymentNotificationController(PaymentService service) {
        this.service = service;
    }

    @PostMapping("/{provider}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Notification d'un prestataire de paiement",
            description = "Déclenche une vérification auprès du prestataire. Peut être répétée sans effet.")
    public void receive(@PathVariable String provider, @RequestBody String body,
            @Parameter(hidden = true) @RequestHeader HttpHeaders headers) {
        service.receive(provider, body, headers);
    }
}
