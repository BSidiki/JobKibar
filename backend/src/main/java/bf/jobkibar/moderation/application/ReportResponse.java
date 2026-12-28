package bf.jobkibar.moderation.application;

import bf.jobkibar.moderation.domain.NoticeReport;
import bf.jobkibar.moderation.domain.ReportReason;
import bf.jobkibar.moderation.domain.ReportStatus;
import bf.jobkibar.recruitment.domain.NoticeStatus;
import java.time.Instant;
import java.util.UUID;

/** @param message texte brut d'un inconnu, à échapper à l'affichage */
public record ReportResponse(
        UUID id, UUID noticeId, String noticeTitle, NoticeStatus noticeStatus, ReportReason reason, String message,
        ReportStatus status, String comment, String handledByName, Instant handledAt, Instant createdAt) {

    static ReportResponse of(NoticeReport report, String handledByName) {
        var notice = report.getNotice();
        return new ReportResponse(report.getId(), notice.getId(), notice.getTitle(), notice.getStatus(),
                report.getReason(), report.getMessage(), report.getStatus(), report.getComment(), handledByName,
                report.getHandledAt(), report.getCreatedAt());
    }
}
