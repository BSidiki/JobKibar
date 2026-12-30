package bf.jobkibar.assistance.application;

import bf.jobkibar.recruitment.domain.NoticeLanguage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * @param language langue de la lettre
 * @param cv       parcours du candidat en texte, sans nom, coordonnées ni photo : l'application les retire
 * @param note     ce que le candidat veut mettre en avant, facultatif
 */
public record LetterRequest(@NotNull UUID noticeId, @NotNull NoticeLanguage language, @NotNull LetterStyle style,
        @NotBlank @Size(max = 12_000) String cv, @Size(max = 600) String note) {

    /** Masque les textes du candidat : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "LetterRequest[noticeId=" + noticeId + ", language=" + language + ", style=" + style + "]";
    }
}
