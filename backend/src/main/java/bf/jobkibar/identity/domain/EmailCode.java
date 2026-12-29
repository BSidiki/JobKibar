package bf.jobkibar.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Dernier code envoyé à un compte pour un usage. Six chiffres se devinent vite : le code ne tient que par sa courte
 * durée, le nombre d'essais et le nombre d'envois. À ne lire et modifier que sous le verrou du compte.
 */
@Entity
@Table(name = "email_code")
public class EmailCode {

    public static final Duration LIFETIME = Duration.ofMinutes(15);
    public static final int MAX_FAILED_ATTEMPTS = 5;
    /** Avec les essais ci-dessus : 25 tentatives par jour au plus, sur un million de codes. */
    public static final int MAX_SENT_PER_PERIOD = 5;
    public static final Duration PERIOD = Duration.ofHours(24);
    public static final Duration MIN_INTERVAL = Duration.ofMinutes(1);

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private EmailCodePurpose purpose;

    @Column(name = "code_hash")
    private String codeHash;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "period_started_at", nullable = false)
    private Instant periodStartedAt;

    @Column(name = "sent_in_period", nullable = false)
    private int sentInPeriod;

    protected EmailCode() {
    }

    public EmailCode(UUID userId, EmailCodePurpose purpose, String codeHash, Instant now) {
        this.userId = userId;
        this.purpose = purpose;
        this.periodStartedAt = now;
        replace(codeHash, now);
    }

    /** Attente avant de pouvoir envoyer un autre code ; nulle ou négative : l'envoi est permis. */
    public Duration waitBeforeNext(Instant now) {
        boolean exhausted = sentInPeriod >= MAX_SENT_PER_PERIOD && now.isBefore(periodStartedAt.plus(PERIOD));
        return Duration.between(now, exhausted ? periodStartedAt.plus(PERIOD) : sentAt.plus(MIN_INTERVAL));
    }

    /** Remplace le code : le précédent ne sert plus. */
    public void replace(String codeHash, Instant now) {
        if (!now.isBefore(periodStartedAt.plus(PERIOD))) {
            periodStartedAt = now;
            sentInPeriod = 0;
        }
        this.codeHash = codeHash;
        this.sentAt = now;
        this.failedAttempts = 0;
        this.sentInPeriod++;
    }

    public boolean isUsable(Instant now) {
        return codeHash != null && failedAttempts < MAX_FAILED_ATTEMPTS && now.isBefore(sentAt.plus(LIFETIME));
    }

    public void recordFailure() {
        failedAttempts++;
    }

    public void consume() {
        codeHash = null;
    }

    public UUID getId() {
        return id;
    }

    public String getCodeHash() {
        return codeHash;
    }
}
