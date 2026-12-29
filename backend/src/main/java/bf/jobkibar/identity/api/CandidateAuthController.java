package bf.jobkibar.identity.api;

import bf.jobkibar.identity.application.AuthService;
import bf.jobkibar.identity.application.CandidateAccountService;
import bf.jobkibar.identity.application.CandidateLoginRequest;
import bf.jobkibar.identity.application.EmailCodeService;
import bf.jobkibar.identity.application.LoginThrottle;
import bf.jobkibar.identity.application.PasswordResetCodeRequest;
import bf.jobkibar.identity.application.PasswordResetRequest;
import bf.jobkibar.identity.application.RegistrationRequest;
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

/** Le renouvellement et la déconnexion sont ceux de {@link AuthController}. */
@RestController
@RequestMapping("/api/v1/auth/candidate")
@Tag(name = "Candidat : compte")
public class CandidateAuthController {

    private final CandidateAccountService accounts;
    private final AuthService authService;
    private final LoginThrottle loginThrottle;
    private final EmailCodeService codes;

    public CandidateAuthController(CandidateAccountService accounts, AuthService authService,
            LoginThrottle loginThrottle, EmailCodeService codes) {
        this.accounts = accounts;
        this.authService = authService;
        this.loginThrottle = loginThrottle;
        this.codes = codes;
    }

    @PostMapping("/register")
    @Operation(summary = "Créer un compte candidat",
            description = "Ouvre aussitôt une session. Répond 409 si l'adresse a déjà un compte candidat.")
    public ResponseEntity<TokenResponse> register(@Valid @RequestBody RegistrationRequest request,
            HttpServletRequest http) {
        return uncached(HttpStatus.CREATED, accounts.register(request, http.getRemoteAddr()));
    }

    @PostMapping("/login")
    @Operation(summary = "Connecter un candidat par son e-mail ou son téléphone",
            description = "Après plusieurs échecs, répond 429 avec le délai d'attente dans l'en-tête Retry-After.")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody CandidateLoginRequest request,
            HttpServletRequest http) {
        return uncached(HttpStatus.OK, loginThrottle.guard(AccountType.CANDIDATE, http.getRemoteAddr(), request.identifier(),
                () -> authService.loginCandidate(request)));
    }

    @PostMapping("/password-reset/request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Recevoir un code pour un mot de passe oublié",
            description = "Répond 204 que l'adresse ait un compte ou non. Répond 503 si l'envoi d'e-mails est impossible.")
    public void requestPasswordReset(@Valid @RequestBody PasswordResetCodeRequest request, HttpServletRequest http) {
        codes.requestPasswordReset(request, http.getRemoteAddr());
    }

    @PostMapping("/password-reset")
    @Operation(summary = "Choisir un nouveau mot de passe avec le code reçu",
            description = "Ferme toutes les sessions du compte et en ouvre une nouvelle.")
    public ResponseEntity<TokenResponse> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        return uncached(HttpStatus.OK, codes.resetPassword(request));
    }

    private static ResponseEntity<TokenResponse> uncached(HttpStatus status, TokenResponse tokens) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(tokens);
    }
}
