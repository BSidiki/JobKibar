package bf.jobkibar.identity.api;

import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.identity.application.AccountDeletionRequest;
import bf.jobkibar.identity.application.CandidateAccountService;
import bf.jobkibar.identity.application.CandidateProfileRequest;
import bf.jobkibar.identity.application.EmailCodeService;
import bf.jobkibar.identity.application.VerificationCodeRequest;
import bf.jobkibar.identity.application.VerificationRequest;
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
import org.springframework.web.bind.annotation.PutMapping;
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
    private final EmailCodeService codes;

    public CandidateAccountController(CandidateAccountService service, EmailCodeService codes) {
        this.service = service;
        this.codes = codes;
    }

    @PutMapping("/profile")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Donner, changer ou effacer son nom et son téléphone")
    public void updateProfile(@Valid @RequestBody CandidateProfileRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        service.updateProfile(UUID.fromString(token.getSubject()), request);
    }

    @PostMapping("/email-verification/request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Recevoir un code pour vérifier son adresse e-mail",
            description = "Répond 409 si l'adresse est déjà vérifiée, 429 avec Retry-After si un code vient de partir.")
    public void requestVerification(@Valid @RequestBody VerificationCodeRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, HttpServletRequest http) {
        codes.requestVerification(UUID.fromString(token.getSubject()), request, http.getRemoteAddr());
    }

    @PostMapping("/email-verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Vérifier son adresse e-mail avec le code reçu")
    public void verify(@Valid @RequestBody VerificationRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        codes.verify(UUID.fromString(token.getSubject()), request);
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
