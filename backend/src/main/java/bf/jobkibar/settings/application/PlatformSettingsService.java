package bf.jobkibar.settings.application;

import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.mail.Mailer;
import bf.jobkibar.settings.domain.PlatformSettings;
import bf.jobkibar.settings.infrastructure.PlatformSettingsRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lecture et modification des réglages. Un changement s'applique dès la requête suivante. */
@Service
@Transactional(readOnly = true)
public class PlatformSettingsService {

    private final PlatformSettingsRepository repository;
    private final AuditTrail audit;
    private final Mailer mailer;
    private final String paymentProvider;

    PlatformSettingsService(PlatformSettingsRepository repository, AuditTrail audit, Mailer mailer,
            @Value("${jobkibar.payment.provider:}") String paymentProvider) {
        this.repository = repository;
        this.audit = audit;
        this.mailer = mailer;
        this.paymentProvider = paymentProvider.isBlank() ? null : paymentProvider.strip();
    }

    public PlatformSettings current() {
        return repository.findById(PlatformSettings.ID).orElseThrow();
    }

    public SettingsResponse get() {
        return respond(current());
    }

    @Transactional
    public SettingsResponse update(SettingsRequest request, UUID actorId) {
        PlatformSettings settings = current();
        if (settings.getVersion() != request.version()) {
            throw ApiException.conflict("Les paramètres ont été modifiés entre-temps. Rechargez la page.");
        }
        Map<String, String> before = valuesOf(settings);
        settings.update(request.advertisingEnabled(), request.alertEmailsEnabled(), request.orangeMoneyEnabled(),
                request.moovMoneyEnabled(), request.corisMoneyEnabled(), request.waveEnabled());
        repository.saveAndFlush(settings);
        audit.updated(AuditSubject.SETTINGS, PlatformSettings.ID, "Paramètres généraux", before, valuesOf(settings),
                actorId);
        return respond(settings);
    }

    private SettingsResponse respond(PlatformSettings settings) {
        return SettingsResponse.of(settings, mailer.isConfigured(), paymentProvider);
    }

    /** Valeurs suivies par le journal, par libellé. */
    private static Map<String, String> valuesOf(PlatformSettings settings) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Publicités", yesNo(settings.isAdvertisingEnabled()));
        values.put("Alertes par e-mail", yesNo(settings.isAlertEmailsEnabled()));
        values.put("Orange Money", yesNo(settings.isOrangeMoneyEnabled()));
        values.put("Moov Money", yesNo(settings.isMoovMoneyEnabled()));
        values.put("Coris Money", yesNo(settings.isCorisMoneyEnabled()));
        values.put("Wave", yesNo(settings.isWaveEnabled()));
        return values;
    }

    private static String yesNo(boolean value) {
        return value ? "oui" : "non";
    }
}
