package bf.jobkibar.advertising.application;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param name montré au public avec chaque publicité ; le reste ne sert qu'aux administrateurs */
public record AdvertiserRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 150) String contactName,
        @Size(max = 40) String contactPhone,
        @Email @Size(max = 254) String contactEmail) {
}
