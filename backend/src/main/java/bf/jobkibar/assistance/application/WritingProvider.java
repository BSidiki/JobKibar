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

    /** Appel long, à faire hors de toute transaction. */
    Written<List<Question>> askQuestions(Interview interview) throws WritingException;

    /** Appel long, à faire hors de toute transaction. */
    Written<InterviewReview> reviewAnswers(Interview interview, List<InterviewReviewRequest.Answer> answers)
            throws WritingException;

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

    /** @param notice texte de l'offre ; vide si elle n'est pas connue. {@code cv} peut l'être aussi */
    record Interview(String jobTitle, String organization, String notice, NoticeLanguage language, String cv) {
    }

    /** @param hint ce que le recruteur cherche à savoir */
    record Question(String question, String hint) {
    }

    /**
     * @param summary impression d'ensemble, en deux ou trois phrases
     * @param oral    conseils pour dire ces réponses à voix haute
     */
    record InterviewReview(String summary, List<Comment> comments, List<String> oral) {
    }

    /**
     * @param number  place de la question, à partir de 1
     * @param good    ce qui convient ; vide s'il n'y a rien à en dire
     * @param improve ce qui est à changer ; vide s'il n'y a rien
     * @param example meilleure réponse possible avec les faits connus
     */
    record Comment(int number, String good, String improve, String example) {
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
