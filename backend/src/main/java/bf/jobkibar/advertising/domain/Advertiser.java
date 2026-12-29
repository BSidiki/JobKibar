package bf.jobkibar.advertising.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Client qui achète des campagnes. Seul son nom est public. */
@Entity
@Table(name = "advertiser")
public class Advertiser extends AuditableEntity {

    @Column(nullable = false)
    private String name;

    @Column(name = "contact_name")
    private String contactName;

    @Column(name = "contact_phone")
    private String contactPhone;

    @Column(name = "contact_email")
    private String contactEmail;

    protected Advertiser() {
    }

    public Advertiser(String name, String contactName, String contactPhone, String contactEmail) {
        update(name, contactName, contactPhone, contactEmail);
    }

    public final void update(String name, String contactName, String contactPhone, String contactEmail) {
        this.name = name.strip();
        this.contactName = clean(contactName);
        this.contactPhone = clean(contactPhone);
        this.contactEmail = clean(contactEmail);
    }

    static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public String getName() {
        return name;
    }

    public String getContactName() {
        return contactName;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public String getContactEmail() {
        return contactEmail;
    }
}
