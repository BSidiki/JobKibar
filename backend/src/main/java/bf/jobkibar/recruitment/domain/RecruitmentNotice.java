package bf.jobkibar.recruitment.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import bf.jobkibar.reference.domain.Category;
import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.Source;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.util.DigestUtils;

/** Avis de recrutement. La base impose elle aussi la complétude et la validation avant publication. */
@Entity
@Table(name = "recruitment_notice")
public class RecruitmentNotice extends AuditableEntity {

    @Version
    @Column(nullable = false)
    private long version;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NoticeStatus status = NoticeStatus.BROUILLON;

    @Column(nullable = false)
    private String title;

    private String description;

    @Enumerated(EnumType.STRING)
    private NoticeLanguage language;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id")
    private Country country;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_id")
    private Source source;

    @Column(name = "source_url")
    private String sourceUrl;

    @Column(name = "publication_date")
    private LocalDate publicationDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "notice_type")
    private NoticeType type;

    private LocalDate deadline;

    @Column(name = "position_count")
    private Integer positionCount;

    @Column(name = "education_level")
    private String educationLevel;

    private String locality;

    @Column(name = "application_url")
    private String applicationUrl;

    @Column(name = "validated_by")
    private UUID validatedBy;

    @Column(name = "validated_at")
    private Instant validatedAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    /** Absent pour un avis saisi à la main. */
    @Embedded
    private CollectedOrigin collected;

    /** Titre, localité et description normalisés, calculés par PostgreSQL ; sert uniquement à la recherche. */
    @Column(name = "search_text", insertable = false, updatable = false)
    private String searchText;

    protected RecruitmentNotice() {
    }

    public RecruitmentNotice(NoticeContent content) {
        update(content);
    }

    /** Brouillon déposé par la collecte assistée. */
    public RecruitmentNotice(NoticeContent content, CollectedOrigin collected) {
        this(content);
        this.collected = collected;
    }

    public final void update(NoticeContent content) {
        if (!status.isEditable()) {
            throw new IllegalStateException("Avis non modifiable au statut " + status);
        }
        this.title = content.title();
        this.description = content.description();
        this.language = content.language();
        this.organization = content.organization();
        this.country = content.country();
        this.category = content.category();
        this.source = content.source();
        this.sourceUrl = content.sourceUrl();
        this.publicationDate = content.publicationDate();
        this.type = content.type();
        this.deadline = content.deadline();
        this.positionCount = content.positionCount();
        this.educationLevel = content.educationLevel();
        this.locality = content.locality();
        this.applicationUrl = content.applicationUrl();
    }

    /** Renseigne l'organisme et la source seulement s'ils manquent. Renvoie faux si rien n'a changé. */
    public boolean completeReferences(Organization organization, Source source) {
        if (!status.isEditable()) {
            throw new IllegalStateException("Avis non modifiable au statut " + status);
        }
        boolean changed = false;
        if (this.organization == null && organization != null) {
            this.organization = organization;
            changed = true;
        }
        if (this.source == null && source != null) {
            this.source = source;
            changed = true;
        }
        return changed;
    }

    /**
     * Empreinte du titre, du texte et de la langue, ou {@code null} si l'un d'eux manque. Même calcul que la fonction
     * PostgreSQL {@code notice_fingerprint}.
     */
    public String originalFingerprint() {
        if (description == null || language == null) {
            return null;
        }
        return DigestUtils.md5DigestAsHex(
                (language + "\n" + title + "\n" + description).getBytes(StandardCharsets.UTF_8));
    }

    /** Champs exigés avant toute vérification et encore absents. */
    public List<String> missingFields() {
        List<String> missing = new ArrayList<>();
        addIfNull(missing, "description", description);
        addIfNull(missing, "language", language);
        addIfNull(missing, "organizationId", organization);
        addIfNull(missing, "countryId", country);
        addIfNull(missing, "categoryId", category);
        addIfNull(missing, "sourceId", source);
        addIfNull(missing, "sourceUrl", sourceUrl);
        addIfNull(missing, "publicationDate", publicationDate);
        return missing;
    }

    /** Le jour de la date limite est encore ouvert aux candidatures. */
    public boolean isDeadlinePassed(LocalDate today) {
        return deadline != null && deadline.isBefore(today);
    }

    public void apply(NoticeAction action, UUID actorId, Instant now) {
        if (!action.isAllowedFrom(status)) {
            throw new IllegalStateException(action + " impossible au statut " + status);
        }
        switch (action) {
            case VALIDATE -> {
                validatedBy = actorId;
                validatedAt = now;
            }
            case PUBLISH -> publishedAt = now;
            case RETURN_TO_DRAFT -> {
                validatedBy = null;
                validatedAt = null;
                publishedAt = null;
            }
            default -> { }
        }
        status = action.target();
    }

    /** Fin automatique de la publication, une fois la date limite passée. */
    public void expire() {
        if (status != NoticeStatus.PUBLIE) {
            throw new IllegalStateException("Expiration impossible au statut " + status);
        }
        status = NoticeStatus.EXPIRE;
    }

    private static void addIfNull(List<String> missing, String field, Object value) {
        if (value == null) {
            missing.add(field);
        }
    }

    public long getVersion() {
        return version;
    }

    public NoticeStatus getStatus() {
        return status;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public NoticeLanguage getLanguage() {
        return language;
    }

    public Organization getOrganization() {
        return organization;
    }

    public Country getCountry() {
        return country;
    }

    public Category getCategory() {
        return category;
    }

    public Source getSource() {
        return source;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public LocalDate getPublicationDate() {
        return publicationDate;
    }

    public NoticeType getType() {
        return type;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public Integer getPositionCount() {
        return positionCount;
    }

    public String getEducationLevel() {
        return educationLevel;
    }

    public String getLocality() {
        return locality;
    }

    public String getApplicationUrl() {
        return applicationUrl;
    }

    public CollectedOrigin getCollected() {
        return collected;
    }

    public UUID getValidatedBy() {
        return validatedBy;
    }

    public Instant getValidatedAt() {
        return validatedAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}
