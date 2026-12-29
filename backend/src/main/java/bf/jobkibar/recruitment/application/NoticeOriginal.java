package bf.jobkibar.recruitment.application;

import bf.jobkibar.recruitment.domain.NoticeLanguage;
import bf.jobkibar.recruitment.domain.NoticeStatus;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;

/**
 * Ce qu'il faut savoir de l'original pour le traduire.
 *
 * @param fingerprint change avec le titre, le texte ou la langue ; nul si le texte ou la langue manque
 */
public record NoticeOriginal(NoticeStatus status, NoticeLanguage language, String fingerprint) {

    static NoticeOriginal of(RecruitmentNotice notice) {
        return new NoticeOriginal(notice.getStatus(), notice.getLanguage(), notice.originalFingerprint());
    }

    /** L'archivage est définitif : plus rien ne change ensuite. */
    public boolean isTranslatable() {
        return fingerprint != null && status != NoticeStatus.ARCHIVE;
    }

    public NoticeLanguage translationLanguage() {
        return language == null ? null : language.other();
    }
}
