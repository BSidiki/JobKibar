package bf.jobkibar.translation.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Texte traduit d'un avis.
 *
 * @param description         texte brut, à échapper à l'affichage
 * @param verified            vrai si l'auteur de la requête a comparé ce texte avec l'original ; faux le masque au public
 * @param originalFingerprint empreinte lue avec l'original : refus s'il a changé depuis
 * @param version             version relue de la traduction ; nulle s'il n'y en avait pas
 */
public record TranslationRequest(
        @NotBlank @Size(max = 300) String title,
        @NotBlank @Size(max = 50_000) String description,
        @NotNull Boolean verified,
        @NotNull String originalFingerprint,
        Long version) {
}
