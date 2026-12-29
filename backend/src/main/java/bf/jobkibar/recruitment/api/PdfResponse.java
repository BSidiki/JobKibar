package bf.jobkibar.recruitment.api;

import bf.jobkibar.document.application.DocumentContent;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

final class PdfResponse {

    private PdfResponse() {
    }

    /** Toujours à enregistrer : un fichier reçu de l'extérieur ne s'affiche pas sur l'origine de l'administration. */
    static ResponseEntity<InputStreamResource> of(DocumentContent document) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(document.contentType()))
                .contentLength(document.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(document.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(document.stream()));
    }
}
