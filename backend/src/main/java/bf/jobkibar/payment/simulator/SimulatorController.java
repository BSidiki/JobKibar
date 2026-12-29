package bf.jobkibar.payment.simulator;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.payment.application.PaymentService;
import bf.jobkibar.payment.application.Transaction;
import io.swagger.v3.oas.annotations.Hidden;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Page du faux prestataire : on y choisit l'issue du paiement. */
@Hidden
@RestController
@Profile("dev | test")
@RequestMapping(SimulatorController.PATH)
class SimulatorController {

    static final String PATH = "/api/v1/public/payments/simulator";

    private final SimulatedProvider provider;
    private final PaymentService payments;

    SimulatorController(SimulatedProvider provider, PaymentService payments) {
        this.provider = provider;
        this.payments = payments;
    }

    @GetMapping("/{token}")
    ResponseEntity<String> page(@PathVariable String token) {
        Transaction transaction = find(token);
        return ResponseEntity.ok().contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8)).body("""
                <!doctype html>
                <html lang="fr">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>Simulateur de paiement</title>
                <style>
                body { font: 18px/1.5 sans-serif; max-width: 32rem; margin: 3rem auto; padding: 0 1rem; }
                button { font: inherit; padding: .7rem 1.2rem; margin: 0 .5rem .5rem 0; }
                .test { background: #fff3cd; padding: .7rem 1rem; }
                </style>
                </head>
                <body>
                <p class="test">Simulateur : aucun argent n'est débité.</p>
                <h1>%s %s</h1>
                <p>Paiement %s</p>
                <form method="post">
                <button name="issue" value="PAID">Simuler un paiement réussi</button>
                <button name="issue" value="FAILED">Simuler un refus</button>
                <button name="issue" value="PENDING">Revenir sans payer</button>
                </form>
                </body>
                </html>
                """.formatted(transaction.amount(), transaction.currency(), transaction.reference()));
    }

    /** Notifie JobKibar comme le ferait un vrai prestataire, puis ramène le client sur le site. */
    @PostMapping("/{token}")
    ResponseEntity<Void> finish(@PathVariable String token, @RequestParam Transaction.State issue) {
        Transaction transaction = find(token);
        if (transaction.state() == Transaction.State.PENDING && issue != Transaction.State.PENDING) {
            provider.complete(token, new Transaction(
                    issue, transaction.reference(), transaction.amount(), transaction.currency()));
            payments.receive(SimulatedProvider.CODE, transaction.reference(), HttpHeaders.EMPTY);
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER)
                .location(URI.create("/premium/?paiement=" + transaction.reference())).build();
    }

    private Transaction find(String token) {
        return provider.find(token).orElseThrow(() -> ApiException.notFound(
                "Ce paiement simulé n'existe plus : le simulateur oublie tout à l'arrêt de l'API."));
    }
}
