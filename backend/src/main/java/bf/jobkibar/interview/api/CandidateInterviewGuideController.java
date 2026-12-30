package bf.jobkibar.interview.api;

import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.interview.application.InterviewGuideResponse;
import bf.jobkibar.interview.application.InterviewGuideService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/candidate/interview-guides")
@PreAuthorize(Roles.IS_CANDIDATE)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Candidat : préparation aux entretiens")
public class CandidateInterviewGuideController {

    private final InterviewGuideService service;

    public CandidateInterviewGuideController(InterviewGuideService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lire les fiches d'entretien",
            description = "Sans Premium, seule la fiche générale a son contenu ; les autres montrent leur titre.")
    public List<InterviewGuideResponse> list(
            @RequestParam(defaultValue = "fr") @Pattern(regexp = "fr|en") String language,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.list(UUID.fromString(token.getSubject()), language);
    }
}
