package bf.jobkibar.payment.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Somme demandée à un candidat. Montant, devise et prestataire ne changent plus après la création. */
@Entity
@Table(name = "payment")
public class Payment extends AuditableEntity {

    @Column(nullable = false, updatable = false)
    private String reference;

    /** {@code null} une fois le compte supprimé. */
    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(nullable = false, updatable = false)
    private String currency;

    @Column(nullable = false, updatable = false)
    private String provider;

    /** Absent des paiements antérieurs au choix du moyen. */
    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private PaymentMethod method;

    @Column(name = "provider_token")
    private String providerToken;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status = PaymentStatus.EN_ATTENTE;

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    protected Payment() {
    }

    public Payment(String reference, UUID userId, BigDecimal amount, String currency, String provider,
            PaymentMethod method) {
        this.reference = reference;
        this.userId = userId;
        this.amount = amount;
        this.currency = currency;
        this.provider = provider;
        this.method = method;
    }

    public void opened(String providerToken) {
        this.providerToken = providerToken;
    }

    /** Un prestataire peut confirmer après coup un paiement que l'on croyait échoué ou expiré : l'argent a bien été versé. */
    public void confirm(Instant now) {
        this.status = PaymentStatus.CONFIRME;
        this.confirmedAt = now;
        this.lastCheckedAt = now;
    }

    /** Sans effet sur un paiement qui n'est plus en attente. */
    public void close(PaymentStatus outcome) {
        if (status == PaymentStatus.EN_ATTENTE) {
            this.status = outcome;
        }
    }

    /** Une nouvelle déclaration du dépôt remet en attente un paiement refusé. */
    public void reopen() {
        if (status == PaymentStatus.ECHOUE) {
            this.status = PaymentStatus.EN_ATTENTE;
        }
    }

    public void checked(Instant now) {
        this.lastCheckedAt = now;
    }

    public boolean isConfirmed() {
        return status == PaymentStatus.CONFIRME;
    }

    public String getReference() {
        return reference;
    }

    public UUID getUserId() {
        return userId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getProvider() {
        return provider;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public String getProviderToken() {
        return providerToken;
    }

    public PaymentStatus getStatus() {
        return status;
    }
}
