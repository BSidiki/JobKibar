package bf.jobkibar.identity.api;

import bf.jobkibar.common.config.OpenApiConfig;
import bf.jobkibar.identity.application.AuthService;
import bf.jobkibar.identity.application.PasswordChangeRequest;
import bf.jobkibar.identity.application.TokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Compte de la personne connectée, quel que soit son rôle. */
@RestController
@RequestMapping("/api/v1/account")
@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Mon compte")
public class AccountController {

    private final AuthService authService;

    public AccountController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/password")
    @Operation(summary = "Changer son mot de passe",
            description = "Ferme toutes les autres sessions et renvoie de nouveaux jetons pour celle-ci.")
    public ResponseEntity<TokenResponse> changePassword(@Valid @RequestBody PasswordChangeRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, HttpServletRequest http) {
        TokenResponse tokens = authService.changePassword(
                UUID.fromString(token.getSubject()), request, http.getRemoteAddr());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens);
    }
}
