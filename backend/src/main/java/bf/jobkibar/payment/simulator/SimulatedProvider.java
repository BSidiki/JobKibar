package bf.jobkibar.payment.simulator;

import bf.jobkibar.payment.application.MobileMoneyProvider;
import bf.jobkibar.payment.application.PaymentOrder;
import bf.jobkibar.payment.application.Transaction;
import bf.jobkibar.payment.domain.PaymentMethod;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

/**
 * Faux prestataire : aucun argent ne circule. N'existe que sur un poste de développement et dans les tests, jamais en
 * production. Les transactions sont en mémoire et disparaissent à l'arrêt de l'API.
 */
@Component
@Profile("dev | test")
public class SimulatedProvider implements MobileMoneyProvider {

    public static final String CODE = "simulateur";

    private final Map<String, Transaction> transactions = new ConcurrentHashMap<>();

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public List<PaymentMethod> methods() {
        return List.of(PaymentMethod.values());
    }

    @Override
    public Checkout open(PaymentOrder order) {
        String token = UUID.randomUUID().toString();
        transactions.put(token,
                new Transaction(Transaction.State.PENDING, order.reference(), order.amount(), order.currency()));
        // Adresse relative : la page s'ouvre aussi depuis un téléphone du réseau local.
        return new Checkout(token, SimulatorController.PATH + "/" + token);
    }

    /** Le corps est la référence seule. Rien n'est signé : l'état vient toujours de {@link #check}. */
    @Override
    public Optional<String> referenceIn(String body, HttpHeaders headers) {
        return body.startsWith("JK-") ? Optional.of(body) : Optional.empty();
    }

    @Override
    public Transaction check(String token) {
        return find(token).orElse(new Transaction(Transaction.State.PENDING, null, null, null));
    }

    Optional<Transaction> find(String token) {
        return Optional.ofNullable(transactions.get(token));
    }

    /** Termine la transaction, avec les valeurs données : les tests en envoient aussi de fausses. */
    public void complete(String token, Transaction outcome) {
        transactions.put(token, outcome);
    }
}
