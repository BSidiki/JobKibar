package bf.jobkibar.advertising.application;

import bf.jobkibar.advertising.domain.Placement;
import bf.jobkibar.common.validation.WebUrl;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * @param name      nom interne, jamais montré au public
 * @param countries codes des pays où la campagne s'affiche
 * @param startDate premier jour inclus, en UTC
 * @param endDate   dernier jour inclus, en UTC
 * @param titleEn   avec {@code textEn}, ou aucun des deux : le français est alors montré à tous
 * @param targetUrl page ouverte au toucher ; absente, la publicité ne mène nulle part
 * @param price     montant convenu, en francs CFA sans centimes ; facultatif, pour information
 * @param version   version relue, obligatoire en modification, ignorée à la création
 */
public record CampaignRequest(
        @NotNull UUID advertiserId,
        @NotBlank @Size(max = 120) String name,
        @NotNull Placement placement,
        @NotEmpty Set<@NotNull String> countries,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotBlank @Size(max = 60) String titleFr,
        @NotBlank @Size(max = 200) String textFr,
        @Size(max = 60) String titleEn,
        @Size(max = 200) String textEn,
        @Size(max = 1000) @WebUrl String targetUrl,
        @Min(0) @Max(1_000_000_000)
        @Digits(integer = 10, fraction = 0, message = "doit être un nombre entier de francs CFA") BigDecimal price,
        Long version) {
}
