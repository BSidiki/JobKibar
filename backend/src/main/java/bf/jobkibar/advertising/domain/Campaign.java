package bf.jobkibar.advertising.domain;

import static bf.jobkibar.advertising.domain.Advertiser.clean;

import bf.jobkibar.common.audit.AuditableEntity;
import bf.jobkibar.reference.domain.Country;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

/** Publicité d'un annonceur, affichée dans un emplacement pendant une période. */
@Entity
@Table(name = "campaign")
public class Campaign extends AuditableEntity {

    @Version
    @Column(nullable = false)
    private long version;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "advertiser_id", nullable = false)
    private Advertiser advertiser;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CampaignStatus status = CampaignStatus.BROUILLON;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Placement placement;

    @ManyToMany
    @JoinTable(name = "campaign_country",
            joinColumns = @JoinColumn(name = "campaign_id"), inverseJoinColumns = @JoinColumn(name = "country_id"))
    @BatchSize(size = 100)
    private Set<Country> countries = new HashSet<>();

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "title_fr", nullable = false)
    private String titleFr;

    @Column(name = "text_fr", nullable = false)
    private String textFr;

    @Column(name = "title_en")
    private String titleEn;

    @Column(name = "text_en")
    private String textEn;

    @Column(name = "target_url")
    private String targetUrl;

    private BigDecimal price;

    @Embedded
    private CampaignImage image;

    protected Campaign() {
    }

    public Campaign(CampaignContent content) {
        update(content);
    }

    public final void update(CampaignContent content) {
        this.advertiser = content.advertiser();
        this.name = content.name().strip();
        this.placement = content.placement();
        this.countries.retainAll(content.countries());
        this.countries.addAll(content.countries());
        this.startDate = content.startDate();
        this.endDate = content.endDate();
        this.titleFr = content.titleFr().strip();
        this.textFr = content.textFr().strip();
        this.titleEn = clean(content.titleEn());
        this.textEn = clean(content.textEn());
        this.targetUrl = clean(content.targetUrl());
        this.price = content.price();
    }

    public void setActive(boolean active) {
        this.status = active ? CampaignStatus.ACTIVE : CampaignStatus.SUSPENDUE;
    }

    /** @param image {@code null} pour une publicité sans image */
    public void setImage(CampaignImage image) {
        this.image = image;
    }

    /** Une seule définition de « en cours » côté Java ; les requêtes de diffusion appliquent la même. */
    public CampaignState stateOn(LocalDate today) {
        if (status == CampaignStatus.BROUILLON) {
            return CampaignState.BROUILLON;
        }
        if (endDate.isBefore(today)) {
            return CampaignState.TERMINEE;
        }
        if (status == CampaignStatus.SUSPENDUE) {
            return CampaignState.SUSPENDUE;
        }
        return startDate.isAfter(today) ? CampaignState.PROGRAMMEE : CampaignState.EN_COURS;
    }

    public long getVersion() {
        return version;
    }

    public Advertiser getAdvertiser() {
        return advertiser;
    }

    public String getName() {
        return name;
    }

    public CampaignStatus getStatus() {
        return status;
    }

    public Placement getPlacement() {
        return placement;
    }

    public Set<Country> getCountries() {
        return countries;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public String getTitleFr() {
        return titleFr;
    }

    public String getTextFr() {
        return textFr;
    }

    public String getTitleEn() {
        return titleEn;
    }

    public String getTextEn() {
        return textEn;
    }

    public String getTargetUrl() {
        return targetUrl;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public CampaignImage getImage() {
        return image;
    }
}
