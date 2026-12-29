package bf.jobkibar.translation.domain;

import bf.jobkibar.common.audit.AuditableEntity;
import bf.jobkibar.recruitment.domain.NoticeLanguage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** Traduction d'un avis. Elle ne vaut que pour le texte original dont elle porte l'empreinte. */
@Entity
@Table(name = "notice_translation")
public class NoticeTranslation extends AuditableEntity {

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "notice_id", nullable = false, updatable = false)
    private UUID noticeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NoticeLanguage language;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String description;

    @Column(name = "original_fingerprint", nullable = false)
    private String originalFingerprint;

    @Column(name = "verified_by")
    private UUID verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    protected NoticeTranslation() {
    }

    public NoticeTranslation(UUID noticeId) {
        this.noticeId = noticeId;
    }

    /** Remplace le texte. Une relecture précédente ne vaut plus pour ce nouveau texte. */
    public void write(NoticeLanguage language, String title, String description, String originalFingerprint) {
        this.language = language;
        this.title = title.strip();
        this.description = description.strip();
        this.originalFingerprint = originalFingerprint;
        this.verifiedBy = null;
        this.verifiedAt = null;
    }

    public void verify(UUID actorId, Instant now) {
        this.verifiedBy = actorId;
        this.verifiedAt = now;
    }

    /** Faux dès que le texte original a changé. */
    public boolean matches(String currentFingerprint) {
        return originalFingerprint.equals(currentFingerprint);
    }

    public boolean isVerified() {
        return verifiedAt != null;
    }

    public long getVersion() {
        return version;
    }

    public UUID getNoticeId() {
        return noticeId;
    }

    public NoticeLanguage getLanguage() {
        return language;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public UUID getVerifiedBy() {
        return verifiedBy;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }
}
