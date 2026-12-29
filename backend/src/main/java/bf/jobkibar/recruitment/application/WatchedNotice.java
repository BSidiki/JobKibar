package bf.jobkibar.recruitment.application;

import java.time.Instant;

/**
 * Avis favori encore ouvert.
 *
 * @param correctedAt      nouvelle publication après correction, depuis l'ajout aux favoris ; nul s'il n'y en a pas
 * @param documentsChanged vrai si un document a été ajouté ou retiré depuis l'ajout aux favoris
 */
public record WatchedNotice(PublicNoticeSummary notice, Instant addedAt, Instant correctedAt, boolean documentsChanged) {
}
