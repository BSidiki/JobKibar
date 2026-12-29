package bf.jobkibar.notification.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import bf.jobkibar.recruitment.domain.NoticeType;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.OrganizationSector;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Critères gardés par un candidat. Ils ne changent pas : seuls le nom et l'alerte se modifient. */
@Entity
@Table(name = "saved_search")
public class SavedSearch extends AuditableEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(nullable = false)
    private String name;

    private String keywords;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false)
    private List<String> countries;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false)
    private List<String> categories;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Enumerated(EnumType.STRING)
    @Column(name = "notice_types", nullable = false)
    private List<NoticeType> types;

    /** Secteurs d'activité de l'organisme. */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private List<OrganizationSector> sectors;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @Column(name = "education_level")
    private String educationLevel;

    private String locality;

    @Column(name = "alert_since")
    private Instant alertSince;

    protected SavedSearch() {
    }

    public SavedSearch(UUID userId, String name, String keywords, List<String> countries, List<String> categories,
            List<NoticeType> types, List<OrganizationSector> sectors, Organization organization, String educationLevel,
            String locality) {
        this.userId = userId;
        this.name = name;
        this.keywords = keywords;
        this.countries = countries;
        this.categories = categories;
        this.types = types;
        this.sectors = sectors;
        this.organization = organization;
        this.educationLevel = educationLevel;
        this.locality = locality;
    }

    /** Vrai si tous les avis y répondraient. */
    public boolean isUnrestricted() {
        return keywords == null && countries.isEmpty() && categories.isEmpty() && types.isEmpty()
                && sectors.isEmpty() && organization == null && educationLevel == null && locality == null;
    }

    public void rename(String name) {
        this.name = name;
    }

    /** Réactivée, une alerte ne revient pas sur les avis parus pendant qu'elle était coupée. */
    public void setAlert(boolean enabled, Instant now) {
        if (enabled != isAlertEnabled()) {
            this.alertSince = enabled ? now : null;
        }
    }

    public boolean isAlertEnabled() {
        return alertSince != null;
    }

    public String getName() {
        return name;
    }

    public String getKeywords() {
        return keywords;
    }

    public List<String> getCountries() {
        return countries;
    }

    public List<String> getCategories() {
        return categories;
    }

    public List<NoticeType> getTypes() {
        return types;
    }

    public List<OrganizationSector> getSectors() {
        return sectors;
    }

    public Organization getOrganization() {
        return organization;
    }

    public String getEducationLevel() {
        return educationLevel;
    }

    public String getLocality() {
        return locality;
    }

    public Instant getAlertSince() {
        return alertSince;
    }
}
