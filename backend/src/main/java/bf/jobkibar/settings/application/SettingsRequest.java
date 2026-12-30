package bf.jobkibar.settings.application;

import jakarta.validation.constraints.NotNull;

/** @param version version relue : l'enregistrement est refusé si les réglages ont changé entre-temps */
public record SettingsRequest(
        @NotNull Long version,
        @NotNull Boolean advertisingEnabled,
        @NotNull Boolean alertEmailsEnabled,
        @NotNull Boolean orangeMoneyEnabled,
        @NotNull Boolean moovMoneyEnabled,
        @NotNull Boolean corisMoneyEnabled,
        @NotNull Boolean waveEnabled) {
}
