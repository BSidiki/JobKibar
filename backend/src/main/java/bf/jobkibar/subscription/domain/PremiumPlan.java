package bf.jobkibar.subscription.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Formule en vente : une durée et un prix en francs CFA. */
@Entity
@Table(name = "premium_plan")
public class PremiumPlan extends AuditableEntity {

    @Column(name = "name_fr", nullable = false)
    private String nameFr;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "duration_days", nullable = false)
    private int durationDays;

    @Column(nullable = false)
    private BigDecimal price;

    @Column(nullable = false)
    private boolean active;

    protected PremiumPlan() {
    }

    public PremiumPlan(String nameFr, String nameEn, int durationDays, BigDecimal price, boolean active) {
        update(nameFr, nameEn, durationDays, price, active);
    }

    /** Les achats déjà commencés gardent leur prix et leur durée. */
    public final void update(String nameFr, String nameEn, int durationDays, BigDecimal price, boolean active) {
        this.nameFr = nameFr.strip();
        this.nameEn = nameEn.strip();
        this.durationDays = durationDays;
        this.price = price;
        this.active = active;
    }

    public String getNameFr() {
        return nameFr;
    }

    public String getNameEn() {
        return nameEn;
    }

    public int getDurationDays() {
        return durationDays;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public boolean isActive() {
        return active;
    }
}
