package bf.jobkibar.notification.application;

import bf.jobkibar.recruitment.application.PublicNoticeSummary;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Nouveaux avis à annoncer à un candidat. Un avis n'y figure qu'une fois, même s'il répond à plusieurs recherches. */
record AlertDigest(List<Section> sections) {

    /** @param others avis qui répondent aussi à cette recherche mais ne sont pas cités, faute de place */
    record Section(UUID searchId, String searchName, List<PublicNoticeSummary> notices, long others) {

        /** Mise en ligne du plus ancien avis cité ; les avis non cités lui sont antérieurs. */
        Instant oldest() {
            return notices.getLast().publishedAt();
        }
    }

    boolean isEmpty() {
        return sections.isEmpty();
    }

    Set<UUID> noticeIds() {
        return sections.stream().flatMap(section -> section.notices().stream())
                .map(PublicNoticeSummary::id).collect(Collectors.toSet());
    }
}
