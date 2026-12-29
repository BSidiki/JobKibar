package bf.jobkibar.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Envoie les alertes le matin. Les passages suivants rattrapent un arrêt du serveur ou une panne du fournisseur. */
@Component
class AlertJob {

    private static final Logger log = LoggerFactory.getLogger(AlertJob.class);

    private final AlertService service;

    AlertJob(AlertService service) {
        this.service = service;
    }

    @Scheduled(cron = "${jobkibar.alerts.cron}", zone = "UTC")
    void run() {
        int count = service.sendDue();
        if (count > 0) {
            log.info("{} e-mails d'alerte envoyés", count);
        }
    }
}
