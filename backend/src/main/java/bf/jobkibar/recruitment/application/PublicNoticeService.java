package bf.jobkibar.recruitment.application;

import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.visibleToPublic;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.recruitment.domain.NoticeStatus;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import bf.jobkibar.recruitment.infrastructure.RecruitmentNoticeRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consultation sans compte : uniquement les avis publiés et encore ouverts. */
@Service
@Transactional(readOnly = true)
public class PublicNoticeService {

    private static final Set<String> SORTABLE = Set.of("publishedAt", "publicationDate", "deadline", "title");

    private final RecruitmentNoticeRepository notices;
    private final VerifiedTranslations translations;
    private final Clock clock;

    PublicNoticeService(RecruitmentNoticeRepository notices, VerifiedTranslations translations,
            Clock clock) {
        this.notices = notices;
        this.translations = translations;
        this.clock = clock;
    }

    public Page<PublicNoticeSummary> search(NoticeSearchCriteria criteria, Pageable pageable) {
        Page<RecruitmentNotice> page = notices.findAll(
                visibleToPublic(LocalDate.now(clock)).and(criteria.toSpecification()),
                SortRules.restrict(pageable, SORTABLE));
        Map<UUID, VerifiedTranslation> translated = translations.of(page.getContent());
        return page.map(notice -> PublicNoticeSummary.of(notice, translated.get(notice.getId())));
    }

    /** Un avis non publié répond comme un avis inexistant. */
    public PublicNoticeDetail get(UUID id) {
        return notices.findById(id)
                .filter(notice -> notice.getStatus() == NoticeStatus.PUBLIE
                        && !notice.isDeadlinePassed(LocalDate.now(clock)))
                .map(notice -> PublicNoticeDetail.of(notice, translations.of(List.of(notice)).get(notice.getId())))
                .orElseThrow(() -> ApiException.notFound("Cet avis est introuvable ou n'est plus publié."));
    }
}
