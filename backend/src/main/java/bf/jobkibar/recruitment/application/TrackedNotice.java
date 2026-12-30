package bf.jobkibar.recruitment.application;

import java.time.LocalDate;

/**
 * Ce qu'il reste à savoir d'un avis que quelqu'un suit : publié, ou expiré après l'avoir été.
 *
 * @param open vrai si le public peut encore le consulter
 */
public record TrackedNotice(boolean open, LocalDate deadline, String categoryCode) {
}
