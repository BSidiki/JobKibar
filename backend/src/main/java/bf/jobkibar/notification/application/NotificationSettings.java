package bf.jobkibar.notification.application;

import jakarta.validation.constraints.NotNull;

/**
 * Réglages des notifications. Les nouvelles offres se règlent recherche par recherche.
 *
 * @param deadlineReminders rappeler la date limite des avis favoris
 * @param noticeUpdates     signaler la correction des avis favoris
 */
public record NotificationSettings(@NotNull Boolean deadlineReminders, @NotNull Boolean noticeUpdates) {
}
