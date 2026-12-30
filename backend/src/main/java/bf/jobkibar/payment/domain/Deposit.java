package bf.jobkibar.payment.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/** Dépôt annoncé pour un paiement. Ce qui désigne la personne est à part, dans {@link DepositSender}. */
@Entity
@Table(name = "deposit")
public class Deposit extends AuditableEntity {

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private PaymentMethod method;

    @Column(name = "account_number", nullable = false, updatable = false)
    private String accountNumber;

    @Column(name = "account_holder", nullable = false, updatable = false)
    private String accountHolder;

    @Column(name = "ussd_code", updatable = false)
    private String ussdCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DepositStatus status = DepositStatus.ATTENDU;

    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "transaction_key")
    private String transactionKey;

    @Column(nullable = false)
    private int declarations;

    @Column(name = "declared_at")
    private Instant declaredAt;

    @Column(name = "decided_by")
    private UUID decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "refusal_reason")
    private String refusalReason;

    protected Deposit() {
    }

    public Deposit(UUID paymentId, DepositAccount account, BigDecimal amount) {
        this.paymentId = paymentId;
        this.method = account.getMethod();
        this.accountNumber = account.getNumber();
        this.accountHolder = account.getHolderName();
        this.ussdCode = account.ussdCodeFor(amount);
    }

    /**
     * Écriture commune d'un identifiant de transaction : ni ponctuation, ni casse, ni confusion entre O et 0 ou I, L et 1. Un
     * même dépôt ne peut pas être présenté deux fois en changeant un signe.
     */
    public static String keyOf(String transactionId) {
        return transactionId.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "")
                .replace('O', '0').replace('I', '1').replace('L', '1');
    }

    public void declare(String transactionId, Instant now) {
        this.transactionId = transactionId;
        this.transactionKey = keyOf(transactionId);
        this.declarations++;
        this.declaredAt = now;
        this.status = DepositStatus.A_VERIFIER;
        this.decidedBy = null;
        this.decidedAt = null;
        this.refusalReason = null;
    }

    public void validate(UUID actorId, Instant now) {
        decide(DepositStatus.VALIDE, actorId, now);
    }

    public void refuse(String reason, UUID actorId, Instant now) {
        decide(DepositStatus.REFUSE, actorId, now);
        this.refusalReason = reason;
    }

    private void decide(DepositStatus outcome, UUID actorId, Instant now) {
        if (status != DepositStatus.A_VERIFIER) {
            throw new IllegalStateException("Dépôt sans déclaration à vérifier");
        }
        this.status = outcome;
        this.decidedBy = actorId;
        this.decidedAt = now;
    }

    public boolean canBeDeclared() {
        return status == DepositStatus.ATTENDU || status == DepositStatus.REFUSE;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getAccountHolder() {
        return accountHolder;
    }

    public String getUssdCode() {
        return ussdCode;
    }

    public DepositStatus getStatus() {
        return status;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public int getDeclarations() {
        return declarations;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public String getRefusalReason() {
        return refusalReason;
    }
}
