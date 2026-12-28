package bf.jobkibar.recruitment.application;

import bf.jobkibar.recruitment.domain.NoticeAction;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Demande de changement de statut.
 *
 * @param version version relue de l'avis : l'action est refusée s'il a changé depuis
 * @param comment motif, obligatoire pour REJECT et SUSPEND
 */
public record NoticeTransitionRequest(
        @NotNull NoticeAction action,
        @NotNull Long version,
        @Size(max = 1000) String comment) {
}
