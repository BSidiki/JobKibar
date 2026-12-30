package bf.jobkibar.payment.domain;

/** Moyens de paiement proposés à l'acheteur. */
public enum PaymentMethod {
    ORANGE_MONEY("Orange Money"),
    MOOV_MONEY("Moov Money"),
    CORIS_MONEY("Coris Money"),
    WAVE("Wave");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    /** Nom de l'opérateur, le même en français et en anglais. */
    public String label() {
        return label;
    }
}
