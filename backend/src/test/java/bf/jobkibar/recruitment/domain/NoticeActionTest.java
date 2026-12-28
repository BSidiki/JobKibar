package bf.jobkibar.recruitment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoticeActionTest {

    @Test
    @DisplayName("Seuls un avis validé ou suspendu peuvent être mis en ligne, et seule la vérification valide")
    void publicationAlwaysFollowsValidation() {
        assertThat(Arrays.stream(NoticeStatus.values()).filter(NoticeAction.PUBLISH::isAllowedFrom))
                .containsExactly(NoticeStatus.VALIDE);
        assertThat(Arrays.stream(NoticeStatus.values()).filter(NoticeAction.RESUME::isAllowedFrom))
                .containsExactly(NoticeStatus.SUSPENDU);
        assertThat(Arrays.stream(NoticeAction.values()).filter(action -> action.target() == NoticeStatus.PUBLIE))
                .containsExactlyInAnyOrder(NoticeAction.PUBLISH, NoticeAction.RESUME);
        assertThat(Arrays.stream(NoticeStatus.values()).filter(NoticeAction.VALIDATE::isAllowedFrom))
                .containsExactly(NoticeStatus.A_VERIFIER);
    }

    @Test
    void archivedNoticeIsFinal() {
        assertThat(NoticeAction.allowedFrom(NoticeStatus.ARCHIVE)).isEmpty();
    }
}
