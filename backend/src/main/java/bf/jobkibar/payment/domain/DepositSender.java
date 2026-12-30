package bf.jobkibar.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Données personnelles d'un dépôt. La base les efface avec le compte. */
@Entity
@Table(name = "deposit_sender")
public class DepositSender {

    @Id
    @Column(name = "deposit_id")
    private UUID depositId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    /** Numéro qui a envoyé l'argent, au format international. */
    @Column(nullable = false)
    private String phone;

    /** Capture en JPEG, ou {@code null}. */
    private byte[] proof;

    protected DepositSender() {
    }

    public DepositSender(UUID depositId, UUID userId, String phone, byte[] proof) {
        this.depositId = depositId;
        this.userId = userId;
        this.phone = phone;
        this.proof = proof;
    }

    /** La capture ne sert qu'à la vérification. */
    public void forgetProof() {
        this.proof = null;
    }

    public byte[] getProof() {
        return proof;
    }
}
