package bf.jobkibar.reference.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Site ou page d'où proviennent des avis de recrutement. */
@Entity
@Table(name = "source")
public class Source extends AuditableEntity {

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String url;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id")
    private Country country;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    /** Vrai seulement si l'utilisation de la source pour la collecte assistée a été autorisée. */
    @Column(name = "collection_authorized", nullable = false)
    private boolean collectionAuthorized;

    @Column(nullable = false)
    private boolean active;

    protected Source() {
    }

    public Source(String name, String url, Country country, Organization organization,
            boolean collectionAuthorized, boolean active) {
        update(name, url, country, organization, collectionAuthorized, active);
    }

    public final void update(String name, String url, Country country, Organization organization,
            boolean collectionAuthorized, boolean active) {
        this.name = name.strip();
        this.url = url;
        this.country = country;
        this.organization = organization;
        this.collectionAuthorized = collectionAuthorized;
        this.active = active;
    }

    public String getName() {
        return name;
    }

    public String getUrl() {
        return url;
    }

    public Country getCountry() {
        return country;
    }

    public Organization getOrganization() {
        return organization;
    }

    public boolean isCollectionAuthorized() {
        return collectionAuthorized;
    }

    public boolean isActive() {
        return active;
    }
}
