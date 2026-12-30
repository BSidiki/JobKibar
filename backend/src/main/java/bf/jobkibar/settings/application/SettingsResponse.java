package bf.jobkibar.settings.application;

import bf.jobkibar.settings.domain.PlatformSettings;

/**
 * @param mailConfigured  faux si ce serveur ne peut envoyer aucun e-mail, quel que soit le réglage
 * @param paymentProvider prestataire choisi au démarrage de l'API ; {@code null} sans paiement en ligne
 */
public record SettingsResponse(
        long version, boolean advertisingEnabled, boolean alertEmailsEnabled, boolean orangeMoneyEnabled,
        boolean moovMoneyEnabled, boolean corisMoneyEnabled, boolean waveEnabled, boolean mailConfigured, String paymentProvider) {

    static SettingsResponse of(PlatformSettings settings, boolean mailConfigured, String paymentProvider) {
        return new SettingsResponse(settings.getVersion(), settings.isAdvertisingEnabled(),
                settings.isAlertEmailsEnabled(), settings.isOrangeMoneyEnabled(), settings.isMoovMoneyEnabled(),
                settings.isCorisMoneyEnabled(), settings.isWaveEnabled(), mailConfigured, paymentProvider);
    }
}
