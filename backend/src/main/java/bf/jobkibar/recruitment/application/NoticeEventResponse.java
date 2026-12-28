package bf.jobkibar.recruitment.application;

import bf.jobkibar.recruitment.domain.NoticeEvent;
import bf.jobkibar.recruitment.domain.NoticeStatus;
import java.time.Instant;
import java.util.UUID;

/** @param actorId absent pour une action automatique */
public record NoticeEventResponse(
        String action, NoticeStatus fromStatus, NoticeStatus toStatus, String comment,
        UUID actorId, String actorName, Instant createdAt) {

    static NoticeEventResponse of(NoticeEvent event, String actorName) {
        return new NoticeEventResponse(event.getAction(), event.getFromStatus(), event.getToStatus(),
                event.getComment(), event.getActorId(), actorName, event.getCreatedAt());
    }
}
