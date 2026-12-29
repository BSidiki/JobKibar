package bf.jobkibar.payment.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Vérifie les paiements en attente, au cas où une notification se serait perdue. */
@Component
class PaymentJob {

    private final PaymentService service;

    PaymentJob(PaymentService service) {
        this.service = service;
    }

    @Scheduled(cron = "${jobkibar.payment.cron}", zone = "UTC")
    void run() {
        service.checkPending();
    }
}
