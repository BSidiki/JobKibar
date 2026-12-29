package bf.jobkibar.recruitment.application;

import bf.jobkibar.recruitment.domain.NoticeLanguage;

/** Traduction relue par un administrateur, à présenter comme telle à côté de l'original. */
public record VerifiedTranslation(NoticeLanguage language, String title, String description) {
}
