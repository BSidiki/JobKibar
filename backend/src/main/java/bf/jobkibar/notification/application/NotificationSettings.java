package bf.jobkibar.notification.application;

import bf.jobkibar.notification.domain.AlertFrequency;
import bf.jobkibar.recruitment.domain.NoticeType;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

/**
 * Réglages des notifications. Les recherches se règlent aussi une par une.
 *
 * @param deadlineReminders rappeler la date limite des avis favoris
 * @param noticeUpdates     signaler la correction des avis favoris
 * @param mutedTypes        sortes d'offres dont les nouveautés ne sont plus annoncées, ni dans l'application ni par e-mail
 * @param frequency         rythme des e-mails d'alerte
 */
public record NotificationSettings(@NotNull Boolean deadlineReminders, @NotNull Boolean noticeUpdates,
        @NotNull Set<@NotNull NoticeType> mutedTypes, @NotNull AlertFrequency frequency) {

    static final NotificationSettings DEFAULT =
            new NotificationSettings(true, true, Set.of(), AlertFrequency.IMMEDIATE);
}
