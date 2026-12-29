package bf.jobkibar.common.exception;

import java.time.Duration;
import java.util.List;

/** Erreur métier prévue. Son message est renvoyé tel quel au client : ne rien y mettre de sensible. */
public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final transient List<FieldViolation> violations;
    private final Duration retryAfter;

    public ApiException(ErrorCode code) {
        this(code, code.defaultMessage(), List.of());
    }

    private ApiException(ErrorCode code, String message, List<FieldViolation> violations) {
        this(code, message, violations, null);
    }

    private ApiException(ErrorCode code, String message, List<FieldViolation> violations, Duration retryAfter) {
        super(message);
        this.code = code;
        this.violations = violations;
        this.retryAfter = retryAfter;
    }

    public static ApiException notFound(String message) {
        return new ApiException(ErrorCode.NOT_FOUND, message, List.of());
    }

    public static ApiException conflict(String message) {
        return new ApiException(ErrorCode.CONFLICT, message, List.of());
    }

    public static ApiException invalidCredentials(String message) {
        return new ApiException(ErrorCode.INVALID_CREDENTIALS, message, List.of());
    }

    public static ApiException tooManyRequests(String message, Duration retryAfter) {
        return new ApiException(ErrorCode.TOO_MANY_REQUESTS, message, List.of(), retryAfter);
    }

    public static ApiException tooLarge() {
        return new ApiException(ErrorCode.PAYLOAD_TOO_LARGE);
    }

    /** Un service externe indispensable à cette requête ne répond pas ou n'est pas configuré. */
    public static ApiException unavailable(String message) {
        return new ApiException(ErrorCode.SERVICE_UNAVAILABLE, message, List.of());
    }

    /** Un champ de la requête désigne une ressource qui n'existe pas. */
    public static ApiException unknownReference(String field, String message) {
        return invalid(List.of(new FieldViolation(field, "UnknownReference", message)));
    }

    public static ApiException invalid(List<FieldViolation> violations) {
        return new ApiException(ErrorCode.VALIDATION_FAILED, ErrorCode.VALIDATION_FAILED.defaultMessage(), violations);
    }

    public ErrorCode getCode() {
        return code;
    }

    public List<FieldViolation> getViolations() {
        return violations;
    }

    /** Délai avant un nouvel essai, ou {@code null} s'il est sans objet. */
    public Duration getRetryAfter() {
        return retryAfter;
    }
}
