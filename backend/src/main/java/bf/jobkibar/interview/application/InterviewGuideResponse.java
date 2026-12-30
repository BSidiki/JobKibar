package bf.jobkibar.interview.application;

import bf.jobkibar.interview.application.InterviewGuide.Question;
import bf.jobkibar.interview.application.InterviewGuide.Section;
import java.util.List;

/**
 * Fiche telle qu'une personne peut la lire.
 *
 * @param questionCount nombre de questions de la fiche, même verrouillée
 * @param locked        vrai s'il faut Premium : conseils et questions sont alors vides
 */
public record InterviewGuideResponse(String code, String title, int questionCount, boolean locked,
        List<Section> sections, List<Question> questions) {

    static InterviewGuideResponse of(InterviewGuide guide, boolean locked) {
        return new InterviewGuideResponse(guide.code(), guide.title(), guide.questions().size(), locked,
                locked ? List.of() : guide.sections(), locked ? List.of() : guide.questions());
    }
}
