package bf.jobkibar.identity.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Rôle administratif. La liste est fixée par les migrations. */
@Entity
@Table(name = "app_role")
public class AppRole extends AuditableEntity {

    @Column(nullable = false, updatable = false)
    private String code;

    @Column(name = "name_fr", nullable = false)
    private String nameFr;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    protected AppRole() {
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
}
