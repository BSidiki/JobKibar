package bf.jobkibar.interview.application;

import java.util.List;

/**
 * Fiche de préparation.
 *
 * @param code     catégorie d'avis à laquelle elle s'applique, ou {@link #GENERAL}
 * @param sections conseils et points à préparer
 */
public record InterviewGuide(String code, String title, List<Section> sections, List<Question> questions) {

    /** Fiche valable pour tous les métiers, lisible sans abonnement. */
    public static final String GENERAL = "GENERAL";

    public record Section(String title, List<String> items) {
    }

    /**
     * @param advice ce que cherche le recruteur et comment répondre
     * @param answer exemple de réponse, à adapter
     */
    public record Question(String question, String advice, String answer) {
    }
}
