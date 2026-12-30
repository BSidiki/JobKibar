package bf.jobkibar.recruitment.application;

import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.publishedAfter;
import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.titleMatchesFirst;
import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.visibleToPublic;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.document.application.DocumentContent;
import bf.jobkibar.document.application.DocumentService;
import bf.jobkibar.recruitment.domain.NoticeStatus;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import bf.jobkibar.recruitment.infrastructure.RecruitmentNoticeRepository;
import bf.jobkibar.recruitment.infrastructure.RecruitmentNoticeRepository.NoticeState;
import bf.jobkibar.recruitment.infrastructure.RecruitmentNoticeRepository.OrganizationCount;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Consultation sans compte : uniquement les avis publiés et encore ouverts. */
@Service
@Transactional(readOnly = true)
public class PublicNoticeService {

    private static final Set<String> SORTABLE = Set.of("publishedAt", "publicationDate", "deadline", "title");
    /** Tri à part : il dépend des mots-clés. */
    private static final String RELEVANCE = "relevance";

    private final RecruitmentNoticeRepository notices;
    private final DocumentService documents;
    private final VerifiedTranslations translations;
    private final Clock clock;

    PublicNoticeService(RecruitmentNoticeRepository notices, DocumentService documents,
            VerifiedTranslations translations, Clock clock) {
        this.notices = notices;
        this.documents = documents;
        this.translations = translations;
        this.clock = clock;
    }

    public Page<PublicNoticeSummary> search(NoticeSearchCriteria criteria, Pageable pageable) {
        if (pageable.getSort().getOrderFor(RELEVANCE) != null) {
            return summaries(titleMatchesFirst(criteria.q()).and(criteria.toSpecification()),
                    PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        }
        return summaries(criteria.toSpecification(), SortRules.restrict(pageable, SORTABLE));
    }

    private Page<PublicNoticeSummary> summaries(Specification<RecruitmentNotice> filter, Pageable pageable) {
        Page<RecruitmentNotice> page =
                notices.findAll(visibleToPublic(LocalDate.now(clock)).and(filter), pageable);
        Map<UUID, VerifiedTranslation> translated = translations.of(page.getContent());
        return page.map(notice -> PublicNoticeSummary.of(notice, translated.get(notice.getId())));
    }

    /**
     * Avis visibles mis en ligne après cette date, les plus récents d'abord.
     *
     * @param excluded avis à laisser de côté
     */
    public Page<PublicNoticeSummary> publishedSince(
            NoticeSearchCriteria criteria, Instant since, Set<UUID> excluded, int limit) {
        Specification<RecruitmentNotice> recent = (root, query, cb) -> excluded.isEmpty()
                ? cb.greaterThan(root.get("publishedAt"), since)
                : cb.and(cb.greaterThan(root.get("publishedAt"), since), cb.not(root.get("id").in(excluded)));
        return summaries(recent.and(criteria.toSpecification()),
                PageRequest.of(0, limit, Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.asc("id"))));
    }

    /** Avis visibles qui répondent à l'une de ces recherches, chacune depuis sa date, les plus récents d'abord. */
    public Page<PublicNoticeSummary> publishedSince(List<DatedSearch> searches, int limit) {
        if (searches.isEmpty()) {
            return Page.empty();
        }
        return summaries(Specification.anyOf(searches.stream()
                        .map(search -> publishedAfter(search.since()).and(search.criteria().toSpecification()))
                        .toList()),
                PageRequest.of(0, limit, Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.asc("id"))));
    }

    /** Nombre d'avis visibles de chacun de ces organismes. Ceux qui n'en ont aucun sont absents. */
    Map<UUID, Long> countByOrganization(Collection<UUID> organizationIds) {
        return organizationIds.isEmpty() ? Map.of()
                : notices.countPublishedByOrganization(organizationIds, LocalDate.now(clock)).stream()
                        .collect(Collectors.toMap(OrganizationCount::organizationId, OrganizationCount::notices));
    }

    public record DatedSearch(NoticeSearchCriteria criteria, Instant since) {
    }

    /** Un avis non publié répond comme un avis inexistant. */
    public PublicNoticeDetail get(UUID id) {
        RecruitmentNotice notice = findVisible(id);
        return PublicNoticeDetail.of(
                notice, documents.list(id), translations.of(List.of(notice)).get(id));
    }

    /** État de ces avis, expirés compris. Un avis retiré n'y figure pas. */
    public Map<UUID, TrackedNotice> tracked(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        LocalDate today = LocalDate.now(clock);
        return notices.findOncePublic(ids).stream().collect(Collectors.toMap(NoticeState::id,
                notice -> new TrackedNotice(notice.status() == NoticeStatus.PUBLIE
                        && (notice.deadline() == null || !notice.deadline().isBefore(today)),
                        notice.deadline(), notice.categoryCode())));
    }

    /**
     * Les documents d'un avis ne sont lisibles que tant que l'avis l'est. N'ouvre pas de transaction : joindre le
     * stockage ne doit pas retenir une connexion à la base.
     */
    @Transactional(propagation = Propagation.SUPPORTS)
    public DocumentContent openDocument(UUID id, UUID documentId) {
        findVisible(id);
        return documents.open(id, documentId);
    }

    private RecruitmentNotice findVisible(UUID id) {
        return notices.findById(id)
                .filter(notice -> notice.getStatus() == NoticeStatus.PUBLIE
                        && !notice.isDeadlinePassed(LocalDate.now(clock)))
                .orElseThrow(() -> ApiException.notFound("Cet avis est introuvable ou n'est plus publié."));
    }
}
