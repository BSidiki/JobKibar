package bf.jobkibar.common.exception;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Traduit toute erreur en « problem detail » (RFC 9457) enrichi d'un code stable.
 * Les messages techniques sont journalisés, jamais renvoyés.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler
    ResponseEntity<Object> handleApi(ApiException ex, WebRequest request) {
        HttpHeaders headers = new HttpHeaders();
        if (ex.getRetryAfter() != null) {
            headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfter().toSeconds()));
        }
        return respond(ex.getCode(), ex.getMessage(), ex.getViolations(), headers, request);
    }

    @ExceptionHandler
    ResponseEntity<Object> handleAuthentication(AuthenticationException ex, WebRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return respond(ErrorCode.UNAUTHENTICATED, headers, request);
    }

    @ExceptionHandler
    ResponseEntity<Object> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        return respond(ErrorCode.ACCESS_DENIED, new HttpHeaders(), request);
    }

    /** Filet de sécurité : deux requêtes simultanées peuvent passer ensemble le contrôle d'unicité du service. */
    @ExceptionHandler
    ResponseEntity<Object> handleDataIntegrity(DataIntegrityViolationException ex, WebRequest request) {
        log.warn("Contrainte d'intégrité refusée par la base", ex);
        return respond(ErrorCode.CONFLICT, new HttpHeaders(), request);
    }

    /** Deux modifications simultanées de la même ressource : la seconde est refusée. */
    @ExceptionHandler
    ResponseEntity<Object> handleOptimisticLocking(OptimisticLockingFailureException ex, WebRequest request) {
        return respond(ErrorCode.CONFLICT, "Cet élément vient d'être modifié. Rechargez-le avant de recommencer.",
                List.of(), new HttpHeaders(), request);
    }

    /** Tri demandé sur une propriété inexistante. */
    @ExceptionHandler
    ResponseEntity<Object> handleUnknownProperty(PropertyReferenceException ex, WebRequest request) {
        FieldViolation violation = new FieldViolation("sort", "UnknownProperty", "Critère de tri inconnu.");
        return respond(ErrorCode.VALIDATION_FAILED, ErrorCode.VALIDATION_FAILED.defaultMessage(),
                List.of(violation), new HttpHeaders(), request);
    }

    @ExceptionHandler
    ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        log.error("Erreur inattendue", ex);
        return respond(ErrorCode.INTERNAL_ERROR, new HttpHeaders(), request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(ErrorCode.VALIDATION_FAILED, ErrorCode.VALIDATION_FAILED.defaultMessage(),
                toViolations(ex.getBindingResult()), headers, request);
    }

    /** Point de passage de toutes les erreurs Spring MVC : JSON illisible, 404, 405, 415... */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ErrorCode code = switch (status.value()) {
            case 404 -> ErrorCode.NOT_FOUND;
            case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
            case 406 -> ErrorCode.NOT_ACCEPTABLE;
            case 413 -> ErrorCode.PAYLOAD_TOO_LARGE;
            case 415 -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
            default -> status.is4xxClientError() ? ErrorCode.MALFORMED_REQUEST : ErrorCode.INTERNAL_ERROR;
        };
        if (code == ErrorCode.INTERNAL_ERROR) {
            log.error("Erreur Spring MVC", ex);
        }
        return respond(code, headers, request);
    }

    private static List<FieldViolation> toViolations(BindingResult result) {
        return result.getAllErrors().stream()
                .map(error -> new FieldViolation(
                        error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName(),
                        error.getCode(),
                        messageOf(error)))
                .toList();
    }

    /** Le message d'une conversion impossible cite des classes Java : il est remplacé. */
    private static String messageOf(ObjectError error) {
        return error instanceof FieldError fieldError && fieldError.isBindingFailure()
                ? "Valeur invalide."
                : error.getDefaultMessage();
    }

    private ResponseEntity<Object> respond(ErrorCode code, HttpHeaders headers, WebRequest request) {
        return respond(code, code.defaultMessage(), List.of(), headers, request);
    }

    private ResponseEntity<Object> respond(ErrorCode code, String message, List<FieldViolation> violations,
            HttpHeaders headers, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), message);
        if (request instanceof ServletWebRequest servletRequest) {
            problem.setInstance(URI.create(servletRequest.getRequest().getRequestURI()));
        }
        problem.setProperty("code", code.name());
        problem.setProperty("timestamp", Instant.now(clock));
        problem.setProperty("errors", violations);
        return ResponseEntity.status(code.status()).headers(headers).body(problem);
    }
}
