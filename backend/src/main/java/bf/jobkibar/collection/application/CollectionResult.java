package bf.jobkibar.collection.application;

import java.util.UUID;

/**
 * Suite donnée à un dépôt.
 *
 * @param title titre de l'avis enregistré, éventuellement corrigé par un administrateur
 */
public record CollectionResult(Outcome outcome, UUID noticeId, String title) {

    public enum Outcome {
        /** Un brouillon attend la relecture d'un administrateur. */
        CREATED,
        /** L'offre était déjà en brouillon : son organisme ou sa source, qui manquait, a été renseigné. */
        COMPLETED,
        /** L'offre existe déjà, quel que soit son statut : rien n'a été enregistré. */
        ALREADY_KNOWN
    }
}
