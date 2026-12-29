package bf.jobkibar.document.application;

import bf.jobkibar.document.domain.DocumentKind;
import bf.jobkibar.document.domain.NoticeDocument;
import java.time.Instant;
import java.util.UUID;

/** @param size taille en octets */
public record DocumentResponse(UUID id, DocumentKind kind, String fileName, long size, Instant addedAt) {

    static DocumentResponse of(NoticeDocument document) {
        return new DocumentResponse(
                document.getId(), document.getKind(), document.getFileName(), document.getSize(),
                document.getCreatedAt());
    }
}
