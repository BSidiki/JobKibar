package bf.jobkibar.recruitment.application;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record DistinctNoticesRequest(@NotNull UUID firstId, @NotNull UUID secondId) {
}
