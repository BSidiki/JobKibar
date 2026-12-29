package bf.jobkibar.notification.application;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Alertes par e-mail. Leur horaire, {@code jobkibar.alerts.cron}, est lu par {@link AlertJob}.
 *
 * @param publicUrl  adresse publique de l'API, pour le lien d'arrêt des alertes ; vide : aucune alerte ne part
 * @param dailyLimit e-mails d'alerte par période, pour laisser aux codes une part du quota du fournisseur
 * @param interval   délai minimal entre deux e-mails au même candidat
 * @param premiumInterval le même délai pour un abonné Premium, plus court
 */
@ConfigurationProperties("jobkibar.alerts")
public record AlertProperties(String publicUrl, int dailyLimit, Duration interval, Duration premiumInterval) {

    public AlertProperties {
        publicUrl = publicUrl == null ? "" : publicUrl.strip().replaceAll("/+$", "");
        if (!publicUrl.isEmpty() && !isWebAddress(publicUrl)) {
            throw new IllegalArgumentException(
                    "JOBKIBAR_PUBLIC_URL doit être une adresse complète, par exemple https://mondomaine.com.");
        }
    }

    boolean isConfigured() {
        return !publicUrl.isEmpty();
    }

    private static boolean isWebAddress(String value) {
        try {
            URI uri = URI.create(value);
            return ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) && uri.getHost() != null;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
