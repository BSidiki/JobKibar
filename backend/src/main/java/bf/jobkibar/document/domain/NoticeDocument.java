package bf.jobkibar.document.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Métadonnées d'un PDF joint à un avis. Le contenu ne change jamais : remplacer, c'est retirer puis joindre. */
@Entity
@Table(name = "notice_document")
public class NoticeDocument {

    public static final String PDF = "application/pdf";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "notice_id", nullable = false, updatable = false)
    private UUID noticeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private DocumentKind kind;

    @Column(name = "file_name", nullable = false, updatable = false)
    private String fileName;

    @Column(name = "content_type", nullable = false, updatable = false)
    private String contentType = PDF;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long size;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, updatable = false, length = 64)
    private String sha256;

    /** Tirée au hasard : ne reprend rien du nom de fichier reçu. */
    @Column(name = "object_key", nullable = false, updatable = false)
    private String objectKey;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "removed_by")
    private UUID removedBy;

    @Column(name = "removed_at")
    private Instant removedAt;

    protected NoticeDocument() {
    }

    public NoticeDocument(UUID noticeId, DocumentKind kind, String fileName, long size, String sha256,
            UUID createdBy, Instant createdAt) {
        this.noticeId = noticeId;
        this.kind = kind;
        this.fileName = fileName;
        this.size = size;
        this.sha256 = sha256;
        this.objectKey = "notices/" + noticeId + "/" + UUID.randomUUID() + ".pdf";
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public void remove(UUID actorId, Instant now) {
        if (removedAt != null) {
            throw new IllegalStateException("Document déjà retiré");
        }
        this.removedBy = actorId;
        this.removedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public DocumentKind getKind() {
        return kind;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSize() {
        return size;
    }

    public String getSha256() {
        return sha256;
    }

    public String getObjectKey() {
        return objectKey;
    }
}
