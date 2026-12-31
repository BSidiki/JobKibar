package bf.jobkibar.assistance.simulator;

import bf.jobkibar.assistance.application.CvRequest;
import bf.jobkibar.assistance.application.InterviewReviewRequest;
import bf.jobkibar.assistance.application.LetterStyle;
import bf.jobkibar.assistance.application.WritingProvider;
import bf.jobkibar.recruitment.domain.NoticeLanguage;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Faux prestataire : rien ne sort de ce serveur et rien n'est facturé. N'existe que sur un poste de développement et dans
 * les tests, jamais en production. La lettre est toujours la même, au poste, à l'organisme et au style près.
 */
@Component
@Profile("dev | test")
public class SimulatedWriter implements WritingProvider {

    public static final String CODE = "simulateur";

    /** Coût fictif, du même ordre que celui d'une vraie lettre. */
    public static final long COST_MICROS = 2_000;

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Recipient recipient() {
        return new Recipient("un simulateur d’essai. Rien ne quitte le serveur de JobKibar.",
                "a test simulator. Nothing leaves the JobKibar server.");
    }

    @Override
    public Written<Letter> writeLetter(LetterOrder order) {
        return new Written<>(order.language() == NoticeLanguage.EN ? english(order) : french(order), COST_MICROS);
    }

    /** Met une majuscule à chaque ligne, et laisse vide ce qui l'est. */
    @Override
    public Written<CvReview> improveCv(CvRequest request) {
        boolean english = request.language() == NoticeLanguage.EN;
        List<Suggestion> suggestions = request.parts().stream().filter(part -> !part.text().isBlank())
                .map(part -> new Suggestion(part.id(), part.text().strip().lines().filter(line -> !line.isBlank())
                        .map(line -> line.substring(0, 1).toUpperCase(Locale.ROOT) + line.substring(1))
                        .collect(Collectors.joining("\n")), english ? "Test: capital letters added." : "Essai : majuscules ajoutées."))
                .toList();
        return new Written<>(new CvReview(suggestions, List.of(english
                ? "Test: state how many people were in your team." : "Essai : précisez la taille de votre équipe.")), COST_MICROS);
    }

    @Override
    public Written<List<Question>> askQuestions(Interview interview) {
        return new Written<>(interview.language() == NoticeLanguage.EN
                ? List.of(new Question("[Test] Can you introduce yourself?", "The recruiter wants a short summary."),
                        new Question("Why do you want this position: " + interview.jobTitle() + "?",
                                "The recruiter checks that you have read the notice."))
                : List.of(new Question("[Essai] Pouvez-vous vous présenter ?", "Le recruteur attend un résumé court."),
                        new Question("Pourquoi voulez-vous ce poste : " + interview.jobTitle() + " ?",
                                "Le recruteur vérifie que vous avez lu l’offre.")), COST_MICROS);
    }

    @Override
    public Written<InterviewReview> reviewAnswers(Interview interview, List<InterviewReviewRequest.Answer> answers) {
        boolean english = interview.language() == NoticeLanguage.EN;
        List<Comment> comments = IntStream.range(0, answers.size()).mapToObj(i -> english
                ? new Comment(i + 1, "Test: clear answer.", "Test: add an example.", "Test: improved answer.")
                : new Comment(i + 1, "Essai : réponse claire.", "Essai : ajoutez un exemple.", "Essai : réponse améliorée."))
                .toList();
        return new Written<>(english
                ? new InterviewReview("Test: good start.", comments, List.of("Test: speak slowly."))
                : new InterviewReview("Essai : bon début.", comments, List.of("Essai : parlez lentement.")), COST_MICROS);
    }

    private static Letter french(LetterOrder order) {
        String first = "[Lettre d’essai, style " + switch (order.style()) {
            case CLASSIQUE -> "classique";
            case MODERNE -> "moderne";
            case CONCIS -> "concis";
        } + "] Votre offre pour le poste « " + order.jobTitle() + " » a retenu toute mon attention.";
        return new Letter("Candidature au poste : " + order.jobTitle(), "Madame, Monsieur,",
                order.style() == LetterStyle.CONCIS
                        ? List.of(first, "Mon parcours, joint à ce message, répond à vos besoins.")
                        : List.of(first, "Le texte définitif reliera ici votre expérience et vos compétences aux "
                                + "missions décrites dans l’offre.",
                                "Rejoindre " + order.organization() + " serait pour moi l’occasion de mettre ce parcours "
                                        + "au service de vos projets. Je reste disponible pour un entretien."),
                "Je vous prie d’agréer, Madame, Monsieur, l’expression de mes salutations distinguées.",
                List.of("Exemple : votre CV ne précise pas votre niveau d’anglais."));
    }

    private static Letter english(LetterOrder order) {
        return new Letter("Application for the position: " + order.jobTitle(), "Dear Hiring Manager,",
                List.of("[Test letter] I am writing to apply for the position of " + order.jobTitle() + " at "
                        + order.organization() + ".", "The final text will link your experience and skills to the "
                        + "duties described in the notice."),
                "Yours faithfully,", List.of("Example: your CV does not state your level of French."));
    }
}
