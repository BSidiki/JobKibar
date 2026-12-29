package bf.jobkibar.recruitment.application;

import java.time.Instant;
import java.util.UUID;

/** @param notice contenu de l'avis ; nul s'il est {@link Availability#RETIRE} */
public record FavoriteResponse(
        UUID noticeId, Instant addedAt, Availability availability, PublicNoticeSummary notice) {

    public enum Availability {
        /** Publié et encore ouvert. */
        OUVERT,
        /** Date limite dépassée : la fiche complète n'est plus servie. */
        EXPIRE,
        /** Suspendu, archivé ou en correction : son contenu actuel n'est pas public. */
        RETIRE
    }
}
