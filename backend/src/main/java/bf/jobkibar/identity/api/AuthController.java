package bf.jobkibar.identity.api;

import bf.jobkibar.identity.application.AuthService;
import bf.jobkibar.identity.application.LoginRequest;
import bf.jobkibar.identity.application.LoginThrottle;
import bf.jobkibar.identity.application.RefreshRequest;
import bf.jobkibar.identity.application.TokenResponse;
import bf.jobkibar.identity.domain.AccountType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentification")
public class AuthController {

    private final AuthService authService;
    private final LoginThrottle loginThrottle;

    public AuthController(AuthService authService, LoginThrottle loginThrottle) {
        this.authService = authService;
        this.loginThrottle = loginThrottle;
    }

    @PostMapping("/login")
    @Operation(summary = "Connecter un administrateur",
            description = "Après plusieurs échecs, répond 429 avec le délai d'attente dans l'en-tête Retry-After.")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return uncached(loginThrottle.guard(AccountType.ADMIN, http.getRemoteAddr(), request.email(),
                () -> authService.login(AccountType.ADMIN, request)));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renouveler les jetons",
            description = "Le jeton transmis devient inutilisable. Le réutiliser révoque toute la session. "
                    + "Exception pour un candidat : l'ancien jeton est repris tant que le nouveau n'a pas servi.")
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return uncached(authService.refresh(request));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Fermer la session",
            description = "Révoque le jeton de renouvellement. Le jeton d'accès en cours reste valable jusqu'à son expiration.")
    public void logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request);
    }

    private static ResponseEntity<TokenResponse> uncached(TokenResponse tokens) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens);
    }
}
