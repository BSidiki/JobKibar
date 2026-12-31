package bf.jobkibar.assistance.application;

import bf.jobkibar.recruitment.domain.NoticeLanguage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.List;

/**
 * Textes d'un CV à améliorer, sans nom, coordonnées ni photo : l'application les retire.
 *
 * @param language langue de ces textes
 */
public record CvRequest(@NotNull NoticeLanguage language, @NotEmpty @Size(max = 80) List<@NotNull @Valid Part> parts) {

    /** Au-delà, la réponse prendrait trop de temps. */
    private static final int MAX_LENGTH = 9_000;

    /**
     * @param id        choisi par l'application, qui le retrouve dans la réponse
     * @param label     ce qu'est ce texte, par exemple « Tâches : caissière, 2022 »
     * @param text      vide pour demander une proposition à partir du reste
     * @param maxLength place disponible dans le CV
     */
    public record Part(@NotBlank @Size(max = 10) String id, @NotBlank @Size(max = 400) String label,
            @NotNull @Size(max = 1000) String text, @Min(1) @Max(1000) int maxLength) {
    }

    @AssertTrue
    boolean isShortEnough() {
        return parts == null || parts.stream().filter(part -> part != null && part.text() != null && part.label() != null)
                .mapToInt(part -> part.text().length() + part.label().length()).sum() <= MAX_LENGTH;
    }

    @AssertTrue
    boolean isDistinct() {
        return parts == null || parts.stream().filter(part -> part != null).map(Part::id)
                .allMatch(new HashSet<>()::add);
    }

    /** Masque les textes du candidat : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "CvRequest[language=" + language + ", parts=" + (parts == null ? 0 : parts.size()) + "]";
    }
}
