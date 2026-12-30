package bf.jobkibar.moderation.application;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.common.persistence.CommonSpecifications;
import bf.jobkibar.identity.application.UserDirectory;
import bf.jobkibar.moderation.domain.NoticeReport;
import bf.jobkibar.moderation.domain.ReportReason;
import bf.jobkibar.moderation.domain.ReportStatus;
import bf.jobkibar.moderation.infrastructure.NoticeReportRepository;
import bf.jobkibar.recruitment.application.PublicNoticeService;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Réception des signalements des visiteurs et traitement par les administrateurs. */
@Service
@Transactional(readOnly = true)
public class ReportService {

    /** Au-delà, l'avis attend déjà une vérification : un signalement de plus n'apporterait que du bruit. */
    static final int MAX_PENDING_PER_NOTICE = 20;

    private static final Set<String> SORTABLE = Set.of("createdAt", "handledAt");

    private final NoticeReportRepository reports;
    private final PublicNoticeService publicNotices;
    private final UserDirectory users;
    private final Clock clock;

    ReportService(NoticeReportRepository reports, PublicNoticeService publicNotices, UserDirectory users,
            Clock clock) {
        this.reports = reports;
        this.publicNotices = publicNotices;
        this.users = users;
        this.clock = clock;
    }

    /** Seul un avis visible du public peut être signalé : les autres répondent comme un avis inexistant. */
    @Transactional
    public void submit(UUID noticeId, ReportRequest request) {
        String message = clean(request.message());
        if (request.reason() == ReportReason.AUTRE && message == null) {
            throw invalid("message", "NotBlank", "Expliquez ce qui est incorrect.");
        }
        publicNotices.get(noticeId);
        if (reports.countByNoticeIdAndStatus(noticeId, ReportStatus.A_TRAITER) >= MAX_PENDING_PER_NOTICE) {
            throw ApiException.conflict("Cet avis a déjà été signalé plusieurs fois et attend une vérification.");
        }
        reports.save(new NoticeReport(noticeId, request.reason(), message));
    }

    public Page<ReportResponse> search(String text, List<ReportStatus> statuses, List<ReportReason> reasons, UUID noticeId,
            Pageable pageable) {
        Page<NoticeReport> page = reports.findAll(
                Specification.allOf(hasValueIn("status", statuses), hasValueIn("reason", reasons),
                        hasValueIn("noticeId", noticeId == null ? null : List.of(noticeId)), mentions(text)),
                SortRules.restrict(pageable, SORTABLE));
        Map<UUID, String> names = users.fullNames(page.getContent().stream()
                .map(NoticeReport::getHandledBy).filter(Objects::nonNull).distinct().toList());
        return page.map(report -> ReportResponse.of(report,
                report.getHandledBy() == null ? null : names.get(report.getHandledBy())));
    }

    /** Nombre de signalements par état, zéro compris. */
    public Map<ReportStatus, Long> counts() {
        Map<ReportStatus, Long> counts = new EnumMap<>(ReportStatus.class);
        for (ReportStatus status : ReportStatus.values()) {
            counts.put(status, reports.countByStatus(status));
        }
        return counts;
    }

    /** Traite tous ces signalements, ou aucun si l'un d'eux l'est déjà. */
    @Transactional
    public void handle(ReportHandlingRequest request, UUID actorId) {
        if (request.outcome() == ReportStatus.A_TRAITER) {
            throw invalid("outcome", "InvalidOutcome", "Choisissez CORRIGE ou SANS_SUITE.");
        }
        List<NoticeReport> found = reports.findAllById(request.ids());
        if (found.size() != request.ids().size()) {
            throw ApiException.notFound("Un de ces signalements est introuvable.");
        }
        if (found.stream().anyMatch(report -> report.getStatus() != ReportStatus.A_TRAITER)) {
            throw ApiException.conflict("Un de ces signalements a déjà été traité. Rechargez la page.");
        }
        String comment = clean(request.comment());
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        found.forEach(report -> report.handle(request.outcome(), comment, actorId, now));
    }

    /** PostgreSQL refuse le caractère nul dans un texte. */
    private static String clean(String text) {
        String cleaned = text == null ? "" : text.replace("\0", "").strip();
        return StringUtils.hasText(cleaned) ? cleaned : null;
    }

    private static Specification<NoticeReport> hasValueIn(String attribute, List<?> values) {
        return values == null || values.isEmpty()
                ? Specification.unrestricted()
                : (root, query, cb) -> root.get(attribute).in(values);
    }

    /** Fragment du titre de l'avis ou du message, sans tenir compte de la casse. */
    private static Specification<NoticeReport> mentions(String text) {
        if (!StringUtils.hasText(text)) {
            return Specification.unrestricted();
        }
        return CommonSpecifications.<NoticeReport>containsText(text, "message").or((root, query, cb) -> {
            Subquery<UUID> titled = query.subquery(UUID.class);
            Root<RecruitmentNotice> notice = titled.from(RecruitmentNotice.class);
            titled.select(notice.get("id")).where(CommonSpecifications.<RecruitmentNotice>containsText(text, "title")
                    .toPredicate(notice, null, cb));
            return root.get("noticeId").in(titled);
        });
    }

    private static ApiException invalid(String field, String code, String message) {
        return ApiException.invalid(List.of(new FieldViolation(field, code, message)));
    }
}
