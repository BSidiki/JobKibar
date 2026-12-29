package bf.jobkibar.translation.application;

import bf.jobkibar.recruitment.application.NoticeOriginal;
import bf.jobkibar.recruitment.domain.NoticeLanguage;
import bf.jobkibar.translation.domain.NoticeTranslation;
import bf.jobkibar.translation.domain.TranslationState;
import java.time.Instant;

/**
 * Vue d'administration de la traduction d'un avis, existante ou à faire.
 *
 * @param editable            faux si l'avis est archivé, ou si son texte ou sa langue manque
 * @param language            langue de la traduction ; nulle tant que celle de l'original manque
 * @param originalFingerprint à renvoyer à l'enregistrement
 * @param version             à renvoyer à l'enregistrement ; nulle s'il n'y a pas encore de traduction
 */
public record TranslationResponse(
        TranslationState state, boolean editable, NoticeLanguage language, String title, String description,
        String originalFingerprint, Long version, String verifiedByName, Instant verifiedAt, Instant updatedAt) {

    static TranslationResponse none(NoticeOriginal original) {
        return new TranslationResponse(TranslationState.ABSENTE, original.isTranslatable(),
                original.translationLanguage(), null, null, original.fingerprint(), null, null, null, null);
    }

    static TranslationResponse of(NoticeTranslation translation, NoticeOriginal original, String verifierName) {
        TranslationState state = !translation.matches(original.fingerprint()) ? TranslationState.PERIMEE
                : translation.isVerified() ? TranslationState.VERIFIEE : TranslationState.A_VERIFIER;
        return new TranslationResponse(state, original.isTranslatable(), original.translationLanguage(),
                translation.getTitle(), translation.getDescription(), original.fingerprint(),
                translation.getVersion(), verifierName, translation.getVerifiedAt(), translation.getUpdatedAt());
    }
}
