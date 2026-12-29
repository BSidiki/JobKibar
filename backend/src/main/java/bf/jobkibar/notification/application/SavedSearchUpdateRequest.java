package bf.jobkibar.notification.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** @param language langue des e-mails, {@code fr} par défaut */
public record SavedSearchUpdateRequest(
        @NotBlank @Size(max = 80) String name,
        @NotNull Boolean alertEnabled,
        @Pattern(regexp = "fr|en") String language) {
}
