package bf.jobkibar.common.storage;

import java.net.URI;
import java.util.stream.Stream;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Accès au stockage S3. Tout est vide : le dépôt et la lecture de documents sont fermés, le reste de l'API fonctionne.
 * Une configuration incomplète empêche le démarrage.
 *
 * @param endpoint adresse du fournisseur, par exemple {@code https://s3.eu-central-003.backblazeb2.com}
 */
@ConfigurationProperties("jobkibar.storage")
public record StorageProperties(String endpoint, String region, String bucket, String accessKey, String secretKey) {

    public StorageProperties {
        endpoint = clean(endpoint);
        region = clean(region);
        bucket = clean(bucket);
        accessKey = clean(accessKey);
        secretKey = clean(secretKey);
        long missing = Stream.of(endpoint, bucket, accessKey, secretKey).filter(String::isEmpty).count();
        if (missing != 0 && missing != 4) {
            throw new IllegalArgumentException("Stockage des documents incomplet : renseigner ensemble "
                    + "JOBKIBAR_STORAGE_ENDPOINT, _BUCKET, _ACCESS_KEY et _SECRET_KEY, ou les laisser tous vides.");
        }
        if (missing == 0) {
            if (!endpoint.matches("(?i)https?://.+")) {
                throw new IllegalArgumentException("JOBKIBAR_STORAGE_ENDPOINT doit commencer par https:// ou http://.");
            }
            if (region.isEmpty()) {
                throw new IllegalArgumentException("JOBKIBAR_STORAGE_REGION est obligatoire avec le stockage.");
            }
        }
    }

    public boolean isConfigured() {
        return !endpoint.isEmpty();
    }

    URI endpointUri() {
        return URI.create(endpoint);
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }

    /** Masque les clés : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "StorageProperties[endpoint=" + endpoint + ", bucket=" + bucket + "]";
    }
}
