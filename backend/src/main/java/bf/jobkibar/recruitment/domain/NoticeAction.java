package bf.jobkibar.recruitment.domain;

import static bf.jobkibar.recruitment.domain.NoticeStatus.A_VERIFIER;
import static bf.jobkibar.recruitment.domain.NoticeStatus.BROUILLON;
import static bf.jobkibar.recruitment.domain.NoticeStatus.EXPIRE;
import static bf.jobkibar.recruitment.domain.NoticeStatus.PUBLIE;
import static bf.jobkibar.recruitment.domain.NoticeStatus.REJETE;
import static bf.jobkibar.recruitment.domain.NoticeStatus.SUSPENDU;
import static bf.jobkibar.recruitment.domain.NoticeStatus.VALIDE;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Changements de statut qu'un administrateur peut demander, avec leurs statuts de départ et d'arrivée. */
public enum NoticeAction {

    SUBMIT(A_VERIFIER, false, BROUILLON),
    VALIDATE(VALIDE, false, A_VERIFIER),
    REJECT(REJETE, true, A_VERIFIER),
    PUBLISH(PUBLIE, false, VALIDE),
    SUSPEND(SUSPENDU, true, PUBLIE),
    RESUME(PUBLIE, false, SUSPENDU),
    /** Annule la validation : une correction impose une nouvelle vérification. */
    RETURN_TO_DRAFT(BROUILLON, false, A_VERIFIER, VALIDE, SUSPENDU, EXPIRE, REJETE),
    ARCHIVE(NoticeStatus.ARCHIVE, false, BROUILLON, PUBLIE, SUSPENDU, EXPIRE, REJETE);

    private final NoticeStatus target;
    private final boolean commentRequired;
    private final Set<NoticeStatus> origins;

    NoticeAction(NoticeStatus target, boolean commentRequired, NoticeStatus... origins) {
        this.target = target;
        this.commentRequired = commentRequired;
        this.origins = Set.of(origins);
    }

    public static List<NoticeAction> allowedFrom(NoticeStatus status) {
        return Arrays.stream(values()).filter(action -> action.isAllowedFrom(status)).toList();
    }

    public boolean isAllowedFrom(NoticeStatus status) {
        return origins.contains(status);
    }

    public NoticeStatus target() {
        return target;
    }

    /** Un rejet ou une suspension doit être motivé dans l'historique. */
    public boolean isCommentRequired() {
        return commentRequired;
    }
}
