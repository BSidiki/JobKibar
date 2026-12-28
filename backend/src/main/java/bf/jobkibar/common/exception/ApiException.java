package bf.jobkibar.common.exception;

import java.util.List;

/** Erreur métier prévue. Son message est renvoyé tel quel au client : ne rien y mettre de sensible. */
public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final transient List<FieldViolation> violations;

    public ApiException(ErrorCode code) {
        this(code, code.defaultMessage(), List.of());
    }

    private ApiException(ErrorCode code, String message, List<FieldViolation> violations) {
        super(message);
        this.code = code;
        this.violations = violations;
    }

    public static ApiException notFound(String message) {
        return new ApiException(ErrorCode.NOT_FOUND, message, List.of());
    }

    public static ApiException conflict(String message) {
        return new ApiException(ErrorCode.CONFLICT, message, List.of());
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
}
