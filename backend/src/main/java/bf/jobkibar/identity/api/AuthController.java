package bf.jobkibar.identity.api;

import bf.jobkibar.identity.application.AuthService;
import bf.jobkibar.identity.application.LoginRequest;
import bf.jobkibar.identity.application.RefreshRequest;
import bf.jobkibar.identity.application.TokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Connecter un administrateur")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return uncached(authService.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renouveler les jetons",
            description = "Le jeton transmis devient inutilisable. Le réutiliser révoque toute la session.")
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
