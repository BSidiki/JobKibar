package bf.jobkibar.identity.application;

import bf.jobkibar.identity.domain.UserAction;
import bf.jobkibar.identity.domain.UserEvent;
import java.time.Instant;
import java.util.UUID;

public record UserEventResponse(UserAction action, String detail, UUID actorId, String actorName, Instant createdAt) {

    static UserEventResponse of(UserEvent event, String actorName) {
        return new UserEventResponse(
                event.getAction(), event.getDetail(), event.getActorId(), actorName, event.getCreatedAt());
    }
}
