package bf.jobkibar.reporting.application;

import java.time.Instant;
import java.util.UUID;

/** Achat d'une période Premium. Les dates manquent tant que le paiement n'est pas confirmé. */
public record SubscriptionRow(UUID id, SubscriptionState state, String plan, String subscriberName, String subscriberEmail,
        String subscriberPhone, String paymentReference, Instant createdAt, Instant startsAt, Instant endsAt) {
}
