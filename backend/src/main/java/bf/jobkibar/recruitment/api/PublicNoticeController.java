package bf.jobkibar.recruitment.api;

import bf.jobkibar.common.api.PageResponse;
import bf.jobkibar.recruitment.application.NoticeSearchCriteria;
import bf.jobkibar.recruitment.application.PublicNoticeDetail;
import bf.jobkibar.recruitment.application.PublicNoticeService;
import bf.jobkibar.recruitment.application.PublicNoticeSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/notices")
@Tag(name = "Avis de recrutement")
public class PublicNoticeController {

    private final PublicNoticeService service;

    public PublicNoticeController(PublicNoticeService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Rechercher parmi les avis publiés",
            description = "Sans filtre de pays, les avis de tous les pays sont renvoyés.")
    public PageResponse<PublicNoticeSummary> search(
            @ParameterObject @Valid NoticeSearchCriteria criteria,
            @ParameterObject @PageableDefault(size = 20, sort = "publishedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return PageResponse.of(service.search(criteria, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un avis publié")
    public PublicNoticeDetail get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping("/{id}/documents/{documentId}")
    @Operation(summary = "Télécharger un PDF d'origine d'un avis publié")
    public ResponseEntity<InputStreamResource> download(@PathVariable UUID id, @PathVariable UUID documentId) {
        return PdfResponse.of(service.openDocument(id, documentId));
    }
}
