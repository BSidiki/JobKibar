package bf.jobkibar.reporting.application;

import bf.jobkibar.payment.domain.DepositStatus;
import bf.jobkibar.reporting.infrastructure.SalesListings;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consultation des ventes Premium. Rien ne s'y modifie : le prestataire confirme un paiement en ligne, et
 * {@code DepositService} un dépôt direct. */
@Service
@Transactional(readOnly = true)
public class SalesService {

    /** Code de {@code SimulatedProvider}, absent en production. */
    private static final String SIMULATOR = "simulateur";
    static final int MAX_EXPORTED = 10_000;
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC);

    private final SalesListings listings;
    private final Clock clock;

    SalesService(SalesListings listings, Clock clock) {
        this.listings = listings;
        this.clock = clock;
    }

    public Page<PaymentRow> payments(PaymentFilter filter, Pageable pageable) {
        return listings.payments(filter, SIMULATOR, unsorted(pageable));
    }

    public Page<SubscriptionRow> subscriptions(String q, SubscriptionState state, Pageable pageable) {
        return listings.subscriptions(q, state, clock.instant(), unsorted(pageable));
    }

    public Page<DepositRow> deposits(String q, DepositStatus status, Pageable pageable) {
        return listings.deposits(q, status, unsorted(pageable));
    }

    /** Tableau lisible par Excel en français. Sans nom ni adresse : un fichier circule plus facilement qu'une page. */
    public String exportPayments(PaymentFilter filter) {
        StringBuilder csv = new StringBuilder("\uFEFFRéférence;Date (UTC);Formule;Moyen;Montant;Devise;Statut;Simulé\r\n");
        for (PaymentRow row : listings.payments(filter, SIMULATOR, PageRequest.of(0, MAX_EXPORTED))) {
            csv.append(row.reference()).append(';').append(DATE_TIME.format(row.createdAt())).append(';')
                    .append(cell(row.plan())).append(';').append(row.method() == null ? "" : row.method()).append(';')
                    .append(row.amount().toBigInteger()).append(';').append(row.currency()).append(';')
                    .append(row.status()).append(';').append(row.simulated() ? "oui" : "non").append("\r\n");
        }
        return csv.toString();
    }

    /** Entre guillemets, et sans caractère initial qu'un tableur prendrait pour une formule. */
    private static String cell(String text) {
        if (text == null) {
            return "";
        }
        String safe = !text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0 ? "'" + text : text;
        return '"' + safe.replace("\"", "\"\"") + '"';
    }

    private static Pageable unsorted(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    }
}
