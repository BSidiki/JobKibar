package bf.jobkibar.payment.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Vérifie les paiements en attente, au cas où une notification se serait perdue, et clôt les dépôts oubliés. */
@Component
class PaymentJob {

    private final PaymentService service;
    private final DepositService deposits;

    PaymentJob(PaymentService service, DepositService deposits) {
        this.service = service;
        this.deposits = deposits;
    }

    @Scheduled(cron = "${jobkibar.payment.cron}", zone = "UTC")
    void run() {
        service.checkPending();
        deposits.closeForgotten();
    }
}
