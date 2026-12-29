package bf.jobkibar.advertising.application;

import bf.jobkibar.advertising.domain.AdvertiserKind;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param name montré au public avec chaque publicité ; le reste ne sert qu'aux administrateurs
 * @param countryCode code d'un pays actif, ou {@code null}
 */
public record AdvertiserRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 150) String contactName,
        @Size(max = 40) String contactPhone,
        @Email @Size(max = 254) String contactEmail,
        AdvertiserKind kind,
        @Size(max = 2) String countryCode) {
}
