package bf.jobkibar.common.exception;

/**
 * Champ refusé par la validation.
 *
 * @param field   nom du champ
 * @param code    règle enfreinte, par exemple {@code NotBlank}
 * @param message explication en français
 */
public record FieldViolation(String field, String code, String message) {
}
