package bf.jobkibar.payment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import bf.jobkibar.payment.domain.Payment;
import bf.jobkibar.payment.domain.PaymentMethod;
import bf.jobkibar.payment.domain.PaymentStatus;
import bf.jobkibar.payment.infrastructure.PaymentRepository;
import bf.jobkibar.settings.application.PlatformSettingsService;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Configuration et pannes du prestataire, impossibles à provoquer avec le simulateur. */
class PaymentServiceTest {

    private final PlatformSettingsService settings = mock(RETURNS_DEEP_STUBS);
    private final PaymentRepository payments = mock();
    private final MobileMoneyProvider provider = mock();
    private final PaymentConfirmation confirmation = mock();
    private final Payment payment = new Payment("JK-A", UUID.randomUUID(), BigDecimal.TEN, "XOF", "essai",
            PaymentMethod.ORANGE_MONEY);

    @Test
    @DisplayName("Sans prestataire, rien n'est en vente ; un nom inconnu empêche le démarrage")
    void needsKnownProvider() {
        assertThat(service(null).isOpen()).isFalse();
        assertThat(service("essai").isOpen()).isTrue();
        assertThatIllegalArgumentException().isThrownBy(() -> service("simulateur"))
                .withMessageContaining("JOBKIBAR_PAYMENT_PROVIDER");
        assertThatThrownBy(() -> service(" ").create(UUID.randomUUID(), BigDecimal.TEN, PaymentMethod.ORANGE_MONEY))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
    }

    @Test
    @DisplayName("Panne à l'ouverture : le paiement est clos et le client averti")
    void closesWhenOpeningFails() {
        PaymentService service = service("essai");
        when(payments.lockByReference("JK-A")).thenReturn(Optional.of(payment));
        when(provider.open(any())).thenThrow(new IllegalStateException("panne"));
        assertThatThrownBy(() -> service.open(payment)).isInstanceOf(ApiException.class);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.ECHOUE);
    }

    @Test
    @DisplayName("Panne à la vérification : rien n'est confirmé et le prestataire est invité à recommencer")
    void reportsFailedCheck() {
        PaymentService service = service("essai");
        payment.opened("jeton");
        when(payments.findByReference("JK-A")).thenReturn(Optional.of(payment));
        when(provider.referenceIn(anyString(), any())).thenReturn(Optional.of("JK-A"));
        when(provider.check("jeton")).thenThrow(new IllegalStateException("panne"));
        assertThatThrownBy(() -> service.receive("essai", "", HttpHeaders.EMPTY))
                .isInstanceOf(IllegalStateException.class);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.EN_ATTENTE);
        verifyNoInteractions(confirmation);
    }

    private PaymentService service(String code) {
        when(provider.code()).thenReturn("essai");
        when(provider.methods()).thenReturn(List.of(PaymentMethod.ORANGE_MONEY));
        when(settings.current().isOrangeMoneyEnabled()).thenReturn(true);
        return new PaymentService(payments, List.of(provider), new PaymentProperties(code), confirmation,
                settings, new TransactionTemplate(mock(PlatformTransactionManager.class)), Clock.systemUTC());
    }
}
