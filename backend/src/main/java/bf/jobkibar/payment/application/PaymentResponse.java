package bf.jobkibar.payment.application;

import bf.jobkibar.payment.domain.Payment;
import bf.jobkibar.payment.domain.PaymentStatus;
import java.math.BigDecimal;

public record PaymentResponse(String reference, PaymentStatus status, BigDecimal amount, String currency) {

    static PaymentResponse of(Payment payment) {
        return new PaymentResponse(
                payment.getReference(), payment.getStatus(), payment.getAmount(), payment.getCurrency());
    }
}
