package bf.jobkibar.document.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.common.storage.ObjectStorage;
import bf.jobkibar.document.domain.NoticeDocument;
import bf.jobkibar.document.infrastructure.NoticeDocumentRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** PDF joints aux avis. L'appelant décide qui peut lire ou modifier les documents d'un avis. */
@Service
public class DocumentService {

    static final int MAX_PER_NOTICE = 5;
    /** Même limite que {@code spring.servlet.multipart.max-file-size}. */
    static final int MAX_SIZE = 10 * 1024 * 1024;

    private static final int MAX_NAME_LENGTH = 200;
    private static final String EXTENSION = ".pdf";
    /** Certains logiciels écrivent quelques octets avant l'en-tête ; les lecteurs l'acceptent. */
    private static final int HEADER_WINDOW = 1024;

    private final NoticeDocumentRepository documents;
    private final ObjectStorage storage;

    DocumentService(NoticeDocumentRepository documents, ObjectStorage storage) {
        this.documents = documents;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> list(UUID noticeId) {
        return find(noticeId).stream().map(DocumentResponse::of).toList();
    }

    /**
     * Le fichier part vers le stockage en dernier : s'il échoue, la transaction de l'appelant est annulée et aucun
     * document sans fichier ne subsiste. L'inverse, un fichier sans document, est possible mais sans effet.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public DocumentResponse add(UUID noticeId, DocumentUpload upload, UUID actorId, Instant now) {
        byte[] content = upload.content();
        requirePdf(content);
        String sha256 = sha256(content);
        List<NoticeDocument> existing = find(noticeId);
        if (existing.stream().anyMatch(document -> document.getSha256().equals(sha256))) {
            throw ApiException.conflict("Ce fichier est déjà joint à l'avis.");
        }
        if (existing.size() >= MAX_PER_NOTICE) {
            throw ApiException.conflict("Un avis accepte " + MAX_PER_NOTICE + " documents au plus.");
        }
        NoticeDocument document = documents.saveAndFlush(new NoticeDocument(noticeId, upload.kind(),
                cleanName(upload.fileName()), content.length, sha256, actorId, now));
        storage.put(document.getObjectKey(), document.getContentType(), content);
        return DocumentResponse.of(document);
    }

    /** Le document n'est plus servi, mais son fichier reste dans le stockage. Renvoie son nom. */
    @Transactional(propagation = Propagation.MANDATORY)
    public String remove(UUID noticeId, UUID documentId, UUID actorId, Instant now) {
        NoticeDocument document = find(noticeId, documentId);
        document.remove(actorId, now);
        return document.getFileName();
    }

    /** Sans transaction : une lecture lente ne doit pas retenir une connexion à la base. */
    public DocumentContent open(UUID noticeId, UUID documentId) {
        NoticeDocument document = find(noticeId, documentId);
        return new DocumentContent(document.getFileName(), document.getContentType(), document.getSize(),
                storage.open(document.getObjectKey()));
    }

    private List<NoticeDocument> find(UUID noticeId) {
        return documents.findByNoticeIdAndRemovedAtIsNullOrderByKindAscCreatedAtAsc(noticeId);
    }

    private NoticeDocument find(UUID noticeId, UUID documentId) {
        return documents.findByIdAndNoticeIdAndRemovedAtIsNull(documentId, noticeId)
                .orElseThrow(() -> ApiException.notFound("Ce document est introuvable."));
    }

    /** Le contenu fait foi : ni l'extension ni le type annoncé par le navigateur ne sont crus. */
    private static void requirePdf(byte[] content) {
        if (content.length == 0) {
            throw invalid("Empty", "Le fichier est vide.");
        }
        if (content.length > MAX_SIZE) {
            throw ApiException.tooLarge();
        }
        String start = new String(content, 0, Math.min(content.length, HEADER_WINDOW), StandardCharsets.ISO_8859_1);
        if (!start.contains("%PDF-")) {
            throw invalid("NotPdf", "Ce fichier n'est pas un PDF.");
        }
    }

    /** Garde le nom seul, sans chemin ni caractère invisible, et le termine par « .pdf ». */
    static String cleanName(String received) {
        String name = received == null ? "" : received.replaceAll("^.*[/\\\\]", "").replaceAll("\\p{C}", "").strip();
        if (StringUtils.endsWithIgnoreCase(name, EXTENSION)) {
            name = name.substring(0, name.length() - EXTENSION.length()).strip();
        }
        if (name.isEmpty()) {
            name = "document";
        }
        int max = MAX_NAME_LENGTH - EXTENSION.length();
        return (name.length() > max ? name.substring(0, max).strip() : name) + EXTENSION;
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static ApiException invalid(String code, String message) {
        return ApiException.invalid(List.of(new FieldViolation("file", code, message)));
    }
}
