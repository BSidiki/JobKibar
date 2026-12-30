package bf.jobkibar.identity.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param reason gardé dans le journal, même après la suppression du compte */
public record CandidateSuspensionRequest(@NotBlank @Size(max = 500) String reason) {
}
