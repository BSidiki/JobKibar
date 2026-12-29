package bf.jobkibar.translation.api;

import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.translation.application.TranslationRequest;
import bf.jobkibar.translation.application.TranslationResponse;
import bf.jobkibar.translation.application.TranslationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/notices/{noticeId}/translation")
@PreAuthorize(Roles.CAN_MANAGE_RECRUITMENT)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Administration : traductions des avis")
public class AdminTranslationController {

    private final TranslationService service;

    public AdminTranslationController(TranslationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Consulter la traduction", description = "État ABSENTE si l'avis n'est pas encore traduit.")
    public TranslationResponse get(@PathVariable UUID noticeId) {
        return service.get(noticeId);
    }

    @PutMapping
    @Operation(summary = "Enregistrer la traduction",
            description = "Sans effet sur l'avis original. Le public ne la voit que si verified est vrai.")
    public TranslationResponse save(@PathVariable UUID noticeId, @Valid @RequestBody TranslationRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return service.save(noticeId, request, UUID.fromString(token.getSubject()));
    }
}
