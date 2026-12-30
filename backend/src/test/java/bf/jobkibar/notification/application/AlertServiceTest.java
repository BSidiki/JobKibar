package bf.jobkibar.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.mail.Mailer;
import bf.jobkibar.identity.application.UserDirectory;
import bf.jobkibar.notification.domain.AlertRecipient;
import bf.jobkibar.notification.domain.SavedSearch;
import bf.jobkibar.notification.infrastructure.AlertRecipientRepository;
import bf.jobkibar.notification.infrastructure.SavedSearchRepository;
import bf.jobkibar.recruitment.application.PublicNoticeService;
import bf.jobkibar.recruitment.application.PublicNoticeSummary;
import bf.jobkibar.reference.application.PublicOrganizationResponse;
import bf.jobkibar.reference.application.PublicReferenceResponse;
import bf.jobkibar.settings.application.PlatformSettingsService;
import bf.jobkibar.subscription.application.PremiumAccess;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Pannes du fournisseur d'e-mails, impossibles à provoquer avec la vraie boîte de réception de AlertIT. */
class AlertServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-04T07:05:00Z");

    private final PlatformSettingsService settings = mock(RETURNS_DEEP_STUBS);
    private final SavedSearchRepository searches = mock();
    private final AlertRecipientRepository recipients = mock();
    private final PublicNoticeService notices = mock();
    private final UserDirectory users = mock();
    private final PremiumAccess premium = mock();
    private final Mailer mailer = mock();

    @BeforeEach
    void everyoneHasNews() {
        when(mailer.isConfigured()).thenReturn(true);
        when(recipients.findAlertedNotices(any())).thenAnswer(call -> new HashSet<>());
        SavedSearch search = new SavedSearch(
                UUID.randomUUID(), "Compta", "comptable", List.of(), List.of(), List.of(), List.of(), null, null, null);
        search.setAlert(true, NOW.minusSeconds(60));
        when(searches.findByUserIdAndAlertSinceNotNullOrderByCreatedAt(any())).thenReturn(List.of(search));
        PublicReferenceResponse reference = new PublicReferenceResponse("BF", "Burkina Faso", "Burkina Faso");
        PublicNoticeSummary notice = new PublicNoticeSummary(UUID.randomUUID(), "Comptable", null,
                new PublicOrganizationResponse(UUID.randomUUID(), "Organisme", null), reference, reference, null, null,
                null, null, null, null, NOW, null);
        when(notices.publishedSince(any(), any(), any(), anyInt())).thenReturn(new PageImpl<>(List.of(notice)));
    }

    @Test
    @DisplayName("Une adresse refusée ne bloque pas les autres, et ses avis restent à annoncer")
    void continuesAfterFailure() {
        List<UUID> ids = due(3);
        doThrow(ApiException.unavailable("refusé")).when(mailer)
                .sendWithUnsubscribe(eq(emailOf(ids.getFirst())), anyString(), anyString(), anyString());
        assertThat(service("https://exemple.test").sendDue()).isEqualTo(2);
        verify(recipients).markChecked(ids.getFirst(), NOW);
        verify(recipients, never()).recordAlerted(eq(ids.getFirst()), any(), any());
        verify(recipients).recordAlerted(eq(ids.getLast()), any(), any());
    }

    @Test
    @DisplayName("Après trois échecs de suite, l'envoi s'interrompt jusqu'au prochain passage")
    void stopsWhenProviderFails() {
        due(5);
        doThrow(ApiException.unavailable("panne")).when(mailer)
                .sendWithUnsubscribe(anyString(), anyString(), anyString(), anyString());
        assertThat(service("https://exemple.test").sendDue()).isZero();
        verify(mailer, times(3)).sendWithUnsubscribe(anyString(), anyString(), anyString(), anyString());
        verify(recipients, times(3)).markChecked(any(), any());
    }

    @Test
    @DisplayName("Sans adresse publique, donc sans lien d'arrêt, rien ne part")
    void needsPublicAddress() {
        assertThat(service("").sendDue()).isZero();
        verifyNoInteractions(recipients);
    }

    private List<UUID> due(int count) {
        List<UUID> ids = IntStream.range(0, count).mapToObj(i -> UUID.randomUUID()).toList();
        List<AlertRecipient> due = ids.stream().map(id -> {
            AlertRecipient recipient = mock();
            when(recipient.getUserId()).thenReturn(id);
            when(recipient.getLanguage()).thenReturn("fr");
            when(users.verifiedCandidateEmail(id)).thenReturn(Optional.of(emailOf(id)));
            return recipient;
        }).toList();
        when(recipients.findDue(NOW.minus(Duration.ofHours(4)))).thenReturn(due);
        return ids;
    }

    private static String emailOf(UUID id) {
        return id + "@exemple.test";
    }

    private AlertService service(String publicUrl) {
        when(settings.current().isAlertEmailsEnabled()).thenReturn(true);
        return new AlertService(searches, recipients, notices, users, premium, mailer,
                new AlertProperties(publicUrl, 200, Duration.ofHours(20), Duration.ofHours(4)),
                settings, new TransactionTemplate(mock(PlatformTransactionManager.class)), Clock.fixed(NOW, ZoneOffset.UTC));
    }
}
