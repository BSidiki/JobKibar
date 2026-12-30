package bf.jobkibar.settings.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;

/** Ligne unique, créée par la migration. */
@Entity
@Table(name = "platform_settings")
public class PlatformSettings {

    public static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Id
    private UUID id;

    @Version
    private long version;

    @Column(name = "advertising_enabled", nullable = false)
    private boolean advertisingEnabled;

    @Column(name = "alert_emails_enabled", nullable = false)
    private boolean alertEmailsEnabled;

    @Column(name = "orange_money_enabled", nullable = false)
    private boolean orangeMoneyEnabled;

    @Column(name = "moov_money_enabled", nullable = false)
    private boolean moovMoneyEnabled;

    @Column(name = "coris_money_enabled", nullable = false)
    private boolean corisMoneyEnabled;

    @Column(name = "wave_enabled", nullable = false)
    private boolean waveEnabled;

    protected PlatformSettings() {
    }

    public void update(boolean advertising, boolean alertEmails, boolean orangeMoney, boolean moovMoney,
            boolean corisMoney, boolean wave) {
        this.advertisingEnabled = advertising;
        this.alertEmailsEnabled = alertEmails;
        this.orangeMoneyEnabled = orangeMoney;
        this.moovMoneyEnabled = moovMoney;
        this.corisMoneyEnabled = corisMoney;
        this.waveEnabled = wave;
    }

    public long getVersion() {
        return version;
    }

    public boolean isAdvertisingEnabled() {
        return advertisingEnabled;
    }

    public boolean isAlertEmailsEnabled() {
        return alertEmailsEnabled;
    }

    public boolean isOrangeMoneyEnabled() {
        return orangeMoneyEnabled;
    }

    public boolean isMoovMoneyEnabled() {
        return moovMoneyEnabled;
    }

    public boolean isCorisMoneyEnabled() {
        return corisMoneyEnabled;
    }

    public boolean isWaveEnabled() {
        return waveEnabled;
    }
}
