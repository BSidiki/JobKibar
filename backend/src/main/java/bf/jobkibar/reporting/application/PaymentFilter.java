package bf.jobkibar.reporting.application;

import bf.jobkibar.payment.domain.PaymentMethod;
import bf.jobkibar.payment.domain.PaymentStatus;
import java.time.LocalDate;

/**
 * Chaque critère est facultatif.
 *
 * @param q fragment de la référence, du nom ou de l'adresse e-mail
 * @param from premier jour, en UTC
 * @param to dernier jour, compris
 */
public record PaymentFilter(String q, PaymentStatus status, PaymentMethod method, LocalDate from, LocalDate to) {
}
