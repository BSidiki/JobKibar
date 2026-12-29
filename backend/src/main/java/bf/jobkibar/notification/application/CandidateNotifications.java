package bf.jobkibar.notification.application;

import java.util.List;

/**
 * @param unseen        nombre de notifications arrivées depuis la dernière ouverture
 * @param notifications les plus récentes d'abord, déjà vues ou non
 */
public record CandidateNotifications(long unseen, List<CandidateNotification> notifications) {
}
