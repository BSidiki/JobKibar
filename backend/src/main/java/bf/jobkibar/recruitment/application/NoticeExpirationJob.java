package bf.jobkibar.recruitment.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Expire les avis chaque heure, ce qui rattrape aussi un arrêt du serveur à minuit. */
@Component
class NoticeExpirationJob {

    private static final Logger log = LoggerFactory.getLogger(NoticeExpirationJob.class);

    private final NoticeAdministrationService service;

    NoticeExpirationJob(NoticeAdministrationService service) {
        this.service = service;
    }

    @Scheduled(cron = "0 1 * * * *", zone = "UTC")
    void run() {
        int count = service.expireOverdue();
        if (count > 0) {
            log.info("{} avis expirés automatiquement", count);
        }
    }
}
