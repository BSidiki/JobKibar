package bf.jobkibar.payment.domain;

public enum PaymentStatus {
    EN_ATTENTE,
    CONFIRME,
    /** Refusé ou annulé. */
    ECHOUE,
    /** Resté sans issue trop longtemps. */
    EXPIRE
}
