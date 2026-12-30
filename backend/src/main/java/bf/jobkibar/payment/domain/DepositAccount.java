package bf.jobkibar.payment.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import bf.jobkibar.reference.domain.Country;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Numéro Mobile Money de JobKibar, sur lequel les candidats d'un pays déposent le prix de Premium. */
@Entity
@Table(name = "deposit_account")
public class DepositAccount extends AuditableEntity {

    private static final String AMOUNT = "{montant}";

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "country_id")
    private Country country;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod method;

    @Column(nullable = false)
    private String number;

    @Column(name = "holder_name", nullable = false)
    private String holderName;

    /** Code à composer, avec {@value #AMOUNT} à la place du prix ; {@code null} si l'opérateur n'en a pas. */
    @Column(name = "ussd_code")
    private String ussdCode;

    @Column(nullable = false)
    private boolean active;

    protected DepositAccount() {
    }

    public DepositAccount(Country country, PaymentMethod method, String number, String holderName, String ussdCode,
            boolean active) {
        update(country, method, number, holderName, ussdCode, active);
    }

    /** Les dépôts déjà commencés gardent le numéro qui leur a été montré. */
    public final void update(Country country, PaymentMethod method, String number, String holderName, String ussdCode,
            boolean active) {
        this.country = country;
        this.method = method;
        this.number = number.strip();
        this.holderName = holderName.strip();
        this.ussdCode = ussdCode == null || ussdCode.isBlank() ? null : ussdCode.strip();
        this.active = active;
    }

    public Country getCountry() {
        return country;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public String getNumber() {
        return number;
    }

    public String getHolderName() {
        return holderName;
    }

    public String getUssdCode() {
        return ussdCode;
    }

    /** Code prêt à composer pour ce prix ; {@code null} sans code. */
    public String ussdCodeFor(BigDecimal amount) {
        return ussdCode == null ? null : ussdCode.replace(AMOUNT, amount.toBigInteger().toString());
    }

    public boolean isActive() {
        return active;
    }
}
