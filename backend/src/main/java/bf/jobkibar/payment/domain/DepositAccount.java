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

/** Numéro Mobile Money de JobKibar, sur lequel les candidats d'un pays déposent le prix de Premium. */
@Entity
@Table(name = "deposit_account")
public class DepositAccount extends AuditableEntity {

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

    @Column(nullable = false)
    private boolean active;

    protected DepositAccount() {
    }

    public DepositAccount(Country country, PaymentMethod method, String number, String holderName, boolean active) {
        update(country, method, number, holderName, active);
    }

    /** Les dépôts déjà commencés gardent le numéro qui leur a été montré. */
    public final void update(Country country, PaymentMethod method, String number, String holderName, boolean active) {
        this.country = country;
        this.method = method;
        this.number = number.strip();
        this.holderName = holderName.strip();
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

    public boolean isActive() {
        return active;
    }
}
