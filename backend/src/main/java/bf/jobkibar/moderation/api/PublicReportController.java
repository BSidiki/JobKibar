package bf.jobkibar.moderation.api;

import bf.jobkibar.moderation.application.ReportRequest;
import bf.jobkibar.moderation.application.ReportService;
import bf.jobkibar.moderation.application.ReportThrottle;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/notices/{noticeId}/reports")
@Tag(name = "Avis de recrutement")
public class PublicReportController {

    private final ReportService service;
    private final ReportThrottle throttle;

    public PublicReportController(ReportService service, ReportThrottle throttle) {
        this.service = service;
        this.throttle = throttle;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Signaler une information incorrecte",
            description = "Sans compte. Une explication est exigée pour AUTRE. Répond 409 si l'avis a déjà beaucoup "
                    + "de signalements à traiter, et 429 si trop de signalements viennent de la même adresse.")
    public void submit(@PathVariable UUID noticeId, @Valid @RequestBody ReportRequest request,
            HttpServletRequest http) {
        throttle.acquire(http.getRemoteAddr());
        service.submit(noticeId, request);
    }
}
