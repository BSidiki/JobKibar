package bf.jobkibar.translation.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.identity.application.UserDirectory;
import bf.jobkibar.recruitment.application.NoticeAdministrationService;
import bf.jobkibar.recruitment.application.NoticeOriginal;
import bf.jobkibar.translation.domain.NoticeTranslation;
import bf.jobkibar.translation.infrastructure.NoticeTranslationRepository;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Saisie et relecture de la traduction d'un avis, sans jamais toucher à l'original ni à son statut. */
@Service
@Transactional(readOnly = true)
public class TranslationService {

    private final NoticeTranslationRepository translations;
    private final NoticeAdministrationService notices;
    private final UserDirectory users;
    private final Clock clock;

    TranslationService(NoticeTranslationRepository translations, NoticeAdministrationService notices,
            UserDirectory users, Clock clock) {
        this.translations = translations;
        this.notices = notices;
        this.users = users;
        this.clock = clock;
    }

    public TranslationResponse get(UUID noticeId) {
        NoticeOriginal original = notices.original(noticeId);
        return translations.findByNoticeId(noticeId)
                .map(translation -> toResponse(translation, original))
                .orElseGet(() -> TranslationResponse.none(original));
    }

    @Transactional
    public TranslationResponse save(UUID noticeId, TranslationRequest request, UUID actorId) {
        NoticeOriginal original = notices.original(noticeId);
        if (!original.isTranslatable()) {
            throw ApiException.conflict("Cet avis ne peut pas être traduit : il est archivé, ou son texte ou sa"
                    + " langue n'est pas renseigné.");
        }
        if (!original.fingerprint().equals(request.originalFingerprint())) {
            throw ApiException.conflict("Le texte original a changé depuis votre lecture. Rechargez-le pour"
                    + " adapter la traduction.");
        }
        NoticeTranslation translation = translations.findByNoticeId(noticeId).orElse(null);
        Long currentVersion = translation == null ? null : translation.getVersion();
        if (!Objects.equals(currentVersion, request.version())) {
            throw ApiException.conflict("Cette traduction a été modifiée depuis votre lecture. Rechargez-la.");
        }
        if (translation == null) {
            translation = new NoticeTranslation(noticeId);
        }
        translation.write(original.translationLanguage(), request.title(), request.description(),
                original.fingerprint());
        if (request.verified()) {
            translation.verify(actorId, clock.instant().truncatedTo(ChronoUnit.MICROS));
        }
        translation = translations.saveAndFlush(translation);
        notices.recordTranslation(noticeId, request.verified(), actorId);
        return toResponse(translation, original);
    }

    private TranslationResponse toResponse(NoticeTranslation translation, NoticeOriginal original) {
        UUID verifier = translation.getVerifiedBy();
        return TranslationResponse.of(translation, original,
                verifier == null ? null : users.fullNames(List.of(verifier)).get(verifier));
    }
}
