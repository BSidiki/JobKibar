package bf.jobkibar.advertising.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.UUID;

/**
 * Métadonnées de l'image d'une campagne. Remplacer l'image change son identifiant : un client peut donc garder
 * indéfiniment celle qu'il a reçue.
 *
 * @param key clé dans le stockage S3, sans rien reprendre du nom de fichier reçu
 */
@Embeddable
public record CampaignImage(
        @Column(name = "image_id") UUID id,
        @Column(name = "image_key") String key,
        @Column(name = "image_type") String contentType,
        @Column(name = "image_size") Integer size,
        @Column(name = "image_width") Integer width,
        @Column(name = "image_height") Integer height) {
}
