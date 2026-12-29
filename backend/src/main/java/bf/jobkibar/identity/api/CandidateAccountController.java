package bf.jobkibar.identity.api;

import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.identity.application.AccountDeletionRequest;
import bf.jobkibar.identity.application.CandidateAccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/candidate/account")
@PreAuthorize(Roles.IS_CANDIDATE)
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Candidat : compte")
public class CandidateAccountController {

    private final CandidateAccountService service;

    public CandidateAccountController(CandidateAccountService service) {
        this.service = service;
    }

    @PostMapping("/deletion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer définitivement son compte",
            description = "Efface aussitôt le compte, ses sessions et ses favoris. Le mot de passe est exigé.")
    public void delete(@Valid @RequestBody AccountDeletionRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, HttpServletRequest http) {
        service.delete(UUID.fromString(token.getSubject()), request, http.getRemoteAddr());
    }
}
