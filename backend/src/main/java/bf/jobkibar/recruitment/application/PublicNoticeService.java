package bf.jobkibar.recruitment.application;

import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.visibleToPublic;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.recruitment.domain.NoticeStatus;
import bf.jobkibar.recruitment.infrastructure.RecruitmentNoticeRepository;
import java.time.Clock;
import java.time.LocalDate;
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
    private final Clock clock;

    PublicNoticeService(RecruitmentNoticeRepository notices, Clock clock) {
        this.notices = notices;
        this.clock = clock;
    }

    public Page<PublicNoticeSummary> search(NoticeSearchCriteria criteria, Pageable pageable) {
        return notices.findAll(
                        visibleToPublic(LocalDate.now(clock)).and(criteria.toSpecification()),
                        SortRules.restrict(pageable, SORTABLE))
                .map(PublicNoticeSummary::of);
    }

    /** Un avis non publié répond comme un avis inexistant. */
    public PublicNoticeDetail get(UUID id) {
        return notices.findById(id)
                .filter(notice -> notice.getStatus() == NoticeStatus.PUBLIE
                        && !notice.isDeadlinePassed(LocalDate.now(clock)))
                .map(PublicNoticeDetail::of)
                .orElseThrow(() -> ApiException.notFound("Cet avis est introuvable ou n'est plus publié."));
    }
}
