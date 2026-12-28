package bf.jobkibar.reference.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "category")
public class Category extends AuditableEntity {

    /** Code technique stable, définitif après création. */
    @Column(nullable = false, updatable = false)
    private String code;

    @Column(name = "name_fr", nullable = false)
    private String nameFr;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(nullable = false)
    private boolean active;

    protected Category() {
    }

    public Category(String code, String nameFr, String nameEn, boolean active) {
        this.code = code;
        update(nameFr, nameEn, active);
    }

    public final void update(String nameFr, String nameEn, boolean active) {
        this.nameFr = nameFr.strip();
        this.nameEn = nameEn.strip();
        this.active = active;
    }

    public String getCode() {
        return code;
    }

    public String getNameFr() {
        return nameFr;
    }

    public String getNameEn() {
        return nameEn;
    }

    public boolean isActive() {
        return active;
    }
}
