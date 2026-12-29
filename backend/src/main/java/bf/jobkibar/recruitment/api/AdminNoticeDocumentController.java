package bf.jobkibar.recruitment.api;

import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.document.application.DocumentResponse;
import bf.jobkibar.document.application.DocumentUpload;
import bf.jobkibar.document.domain.DocumentKind;
import bf.jobkibar.recruitment.application.NoticeAdministrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/notices/{noticeId}/documents")
@PreAuthorize(Roles.CAN_MANAGE_RECRUITMENT)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : avis de recrutement")
public class AdminNoticeDocumentController {

    private final NoticeAdministrationService service;

    public AdminNoticeDocumentController(NoticeAdministrationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les PDF joints")
    public List<DocumentResponse> list(@PathVariable UUID noticeId) {
        return service.documents(noticeId);
    }

    @GetMapping("/{documentId}")
    @Operation(summary = "Télécharger un PDF joint")
    public ResponseEntity<InputStreamResource> download(@PathVariable UUID noticeId, @PathVariable UUID documentId) {
        return PdfResponse.of(service.openDocument(noticeId, documentId));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Joindre un PDF",
            description = "10 Mo et 5 documents au plus, aux statuts BROUILLON et A_VERIFIER. Change la version de l'avis.")
    public DocumentResponse add(@PathVariable UUID noticeId, @RequestParam MultipartFile file,
            @RequestParam DocumentKind kind, @RequestParam long version,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) throws IOException {
        return service.addDocument(noticeId, version,
                new DocumentUpload(kind, file.getOriginalFilename(), file.getBytes()), actor(token));
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Retirer un PDF",
            description = "Aux statuts BROUILLON et A_VERIFIER. Le fichier reste conservé dans le stockage.")
    public void remove(@PathVariable UUID noticeId, @PathVariable UUID documentId, @RequestParam long version,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.removeDocument(noticeId, version, documentId, actor(token));
    }

    private static UUID actor(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
