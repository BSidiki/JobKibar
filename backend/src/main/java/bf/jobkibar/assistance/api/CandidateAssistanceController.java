package bf.jobkibar.assistance.api;

import bf.jobkibar.assistance.application.AssistanceService;
import bf.jobkibar.assistance.application.AssistanceService.Assistance;
import bf.jobkibar.assistance.application.AssistanceService.ImprovedCv;
import bf.jobkibar.assistance.application.AssistanceService.ReviewedInterview;
import bf.jobkibar.assistance.application.AssistanceService.StartedInterview;
import bf.jobkibar.assistance.application.AssistanceService.WrittenLetter;
import bf.jobkibar.assistance.application.CvRequest;
import bf.jobkibar.assistance.application.InterviewRequest;
import bf.jobkibar.assistance.application.InterviewReviewRequest;
import bf.jobkibar.assistance.application.LetterRequest;
import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/candidate/assistance")
@PreAuthorize(Roles.IS_CANDIDATE)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Candidat : aide à la rédaction")
public class CandidateAssistanceController {

    private final AssistanceService service;

    public CandidateAssistanceController(AssistanceService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Savoir si l'aide est ouverte, qui reçoit les textes et combien d'utilisations il reste")
    public Assistance status(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.status(candidate(token));
    }

    @PutMapping("/consent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Accepter l'envoi de ses textes au prestataire")
    public void giveConsent(@Valid @RequestBody ConsentRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.giveConsent(candidate(token), request.textVersion());
    }

    @DeleteMapping("/consent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Retirer son accord")
    public void withdrawConsent(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.withdrawConsent(candidate(token));
    }

    @PostMapping("/letters")
    @Operation(summary = "Rédiger une lettre de motivation", description = "Réservé aux abonnés Premium. Rien n'est "
            + "conservé. Peut prendre une minute.")
    public WrittenLetter writeLetter(@Valid @RequestBody LetterRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.writeLetter(candidate(token), request);
    }

    @PostMapping("/cv")
    @Operation(summary = "Proposer des améliorations de son CV", description = "Réservé aux abonnés Premium. Rien n'est "
            + "conservé. Peut prendre une minute.")
    public ImprovedCv improveCv(@Valid @RequestBody CvRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.improveCv(candidate(token), request);
    }

    @PostMapping("/interviews")
    @Operation(summary = "Commencer un entretien simulé", description = "Réservé aux abonnés Premium. Rend les questions. "
            + "Rien n'est conservé. Peut prendre une minute.")
    public StartedInterview startInterview(@Valid @RequestBody InterviewRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.startInterview(candidate(token), request);
    }

    @PostMapping("/interviews/review")
    @Operation(summary = "Commenter ses réponses à un entretien simulé", description = "Réservé aux abonnés Premium. Rien "
            + "n'est conservé. Peut prendre une minute.")
    public ReviewedInterview reviewInterview(@Valid @RequestBody InterviewReviewRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.reviewInterview(candidate(token), request);
    }

    /** @param textVersion version du texte montré au candidat */
    public record ConsentRequest(@NotBlank @Size(max = 50) String textVersion) {
    }

    private static UUID candidate(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
