package bf.jobkibar.translation.application;

import bf.jobkibar.recruitment.application.VerifiedTranslation;
import bf.jobkibar.recruitment.application.VerifiedTranslations;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import bf.jobkibar.translation.domain.NoticeTranslation;
import bf.jobkibar.translation.infrastructure.NoticeTranslationRepository;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Traductions servies au public : relues, et fidèles au texte original actuel. */
@Component
class VerifiedTranslationProvider implements VerifiedTranslations {

    private final NoticeTranslationRepository translations;

    VerifiedTranslationProvider(NoticeTranslationRepository translations) {
        this.translations = translations;
    }

    @Override
    public Map<UUID, VerifiedTranslation> of(Collection<RecruitmentNotice> notices) {
        if (notices.isEmpty()) {
            return Map.of();
        }
        Map<UUID, RecruitmentNotice> byId = notices.stream()
                .collect(Collectors.toMap(RecruitmentNotice::getId, Function.identity()));
        return translations.findByNoticeIdInAndVerifiedAtIsNotNull(byId.keySet()).stream()
                .filter(found -> found.matches(byId.get(found.getNoticeId()).originalFingerprint()))
                .collect(Collectors.toMap(NoticeTranslation::getNoticeId, found -> new VerifiedTranslation(
                        found.getLanguage(), found.getTitle(), found.getDescription())));
    }
}
