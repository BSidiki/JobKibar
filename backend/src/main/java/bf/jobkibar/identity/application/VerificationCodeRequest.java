package bf.jobkibar.identity.application;

import jakarta.validation.constraints.Pattern;

/** @param language langue de l'e-mail, {@code fr} par défaut */
public record VerificationCodeRequest(@Pattern(regexp = "fr|en") String language) {
}
