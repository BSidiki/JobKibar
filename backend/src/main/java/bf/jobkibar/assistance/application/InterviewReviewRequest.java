package bf.jobkibar.assistance.application;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Réponses d'un entretien simulé, à commenter. Le serveur n'a rien gardé : l'application renvoie aussi les questions. */
public record InterviewReviewRequest(@NotNull @Valid InterviewRequest interview,
        @NotEmpty @Size(max = 8) List<@NotNull @Valid Answer> answers) {

    /** @param answer vide si le candidat a passé la question */
    public record Answer(@NotBlank @Size(max = 500) String question, @NotNull @Size(max = 1500) String answer) {

        @Override
        public String toString() {
            return "Answer[]";
        }
    }

    @AssertTrue
    boolean isAnswered() {
        return answers == null || answers.stream()
                .anyMatch(one -> one != null && one.answer() != null && !one.answer().isBlank());
    }
}
