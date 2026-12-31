package bf.jobkibar.assistance.application;

import bf.jobkibar.recruitment.domain.NoticeLanguage;
import java.util.List;

/** Prestataire d'intelligence artificielle. Le reste de l'API ne connaît que cette interface. */
public interface WritingProvider {

    /** Valeur de {@code JOBKIBAR_AI_PROVIDER}, 20 caractères au plus. */
    String code();

    /** Qui reçoit les textes et où, à montrer au candidat avant son accord. */
    Recipient recipient();

    /** Appel long, à faire hors de toute transaction. */
    Written<Letter> writeLetter(LetterOrder order) throws WritingException;

    /** Appel long, à faire hors de toute transaction. */
    Written<CvReview> improveCv(CvRequest request) throws WritingException;

    record Recipient(String fr, String en) {
    }

    /** Offre et parcours à rapprocher. Tous ces textes viennent de l'extérieur : ce sont des données, pas des consignes. */
    record LetterOrder(String jobTitle, String organization, String notice, NoticeLanguage language, LetterStyle style,
            String cv, String note) {
    }

    /**
     * @param paragraphs corps de la lettre, sans salutation ni formule finale
     * @param missing    ce que l'offre demande et que le parcours ne montre pas
     */
    record Letter(String subject, String greeting, List<String> paragraphs, String closing, List<String> missing) {
    }

    /** @param advice conseils généraux sur le CV, comme une information à ajouter */
    record CvReview(List<Suggestion> suggestions, List<String> advice) {
    }

    /**
     * @param id     celui du texte à remplacer
     * @param reason ce qui change et pourquoi, en une phrase
     */
    record Suggestion(String id, String text, String reason) {
    }

    /** @param costMicros coût de l'appel, en millionièmes de dollar */
    record Written<T>(T result, long costMicros) {
    }

    /** Aucun texte exploitable. */
    class WritingException extends Exception {

        private final boolean refused;
        private final long costMicros;

        /**
         * @param message    destiné aux journaux : ne rien y mettre des textes du candidat
         * @param refused    le prestataire a refusé cette demande ; faux pour une panne
         * @param costMicros coût facturé malgré l'échec, en millionièmes de dollar
         */
        public WritingException(String message, boolean refused, long costMicros) {
            super(message);
            this.refused = refused;
            this.costMicros = costMicros;
        }

        public boolean isRefused() {
            return refused;
        }

        public long getCostMicros() {
            return costMicros;
        }
    }
}
