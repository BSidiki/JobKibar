package bf.jobkibar.notification.application;

import bf.jobkibar.recruitment.application.PublicNoticeSummary;
import java.util.List;

/**
 * Avis parus qui répondent aux alertes d'un candidat.
 *
 * @param unseen  nombre d'avis parus depuis la dernière ouverture des nouveautés
 * @param notices les plus récents d'abord, déjà vus ou non
 */
public record CandidateNews(long unseen, List<PublicNoticeSummary> notices) {
}
