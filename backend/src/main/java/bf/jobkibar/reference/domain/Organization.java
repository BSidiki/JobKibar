package bf.jobkibar.reference.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Organisme qui recrute. */
@Entity
@Table(name = "organization")
public class Organization extends AuditableEntity {

    @Column(nullable = false)
    private String name;

    private String acronym;

    /** Absent pour un organisme régional ou international. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id")
    private Country country;

    @Column(name = "website_url")
    private String websiteUrl;

    @Column(nullable = false)
    private boolean active;

    protected Organization() {
    }

    public Organization(String name, String acronym, Country country, String websiteUrl, boolean active) {
        update(name, acronym, country, websiteUrl, active);
    }

    public final void update(String name, String acronym, Country country, String websiteUrl, boolean active) {
        this.name = name.strip();
        this.acronym = acronym == null || acronym.isBlank() ? null : acronym.strip();
        this.country = country;
        this.websiteUrl = websiteUrl;
        this.active = active;
    }

    public String getName() {
        return name;
    }

    public String getAcronym() {
        return acronym;
    }

    public Country getCountry() {
        return country;
    }

    public String getWebsiteUrl() {
        return websiteUrl;
    }

    public boolean isActive() {
        return active;
    }
}
