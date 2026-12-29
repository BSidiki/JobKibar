package bf.jobkibar.recruitment.domain;

/** Langue d'un texte : l'original d'un avis, ou sa traduction. */
public enum NoticeLanguage {
    FR, EN;

    /** Langue dans laquelle traduire un texte écrit dans celle-ci. */
    public NoticeLanguage other() {
        return this == FR ? EN : FR;
    }
}
