package bf.jobkibar.payment.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param provider code du prestataire qui reçoit les nouveaux paiements ; vide : rien n'est en vente */
@ConfigurationProperties("jobkibar.payment")
public record PaymentProperties(String provider) {

    public PaymentProperties {
        provider = provider == null ? "" : provider.strip();
    }
}
