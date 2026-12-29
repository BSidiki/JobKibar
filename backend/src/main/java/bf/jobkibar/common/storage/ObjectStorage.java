package bf.jobkibar.common.storage;

import bf.jobkibar.common.exception.ApiException;
import jakarta.annotation.PreDestroy;
import java.io.InputStream;
import java.time.Duration;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/** Fichiers du bucket S3. Aucune suppression : la clé d'accès n'a besoin que de lire et d'écrire. */
@Component
public class ObjectStorage {

    private static final Logger log = LoggerFactory.getLogger(ObjectStorage.class);

    private final String bucket;
    /** Absent si le stockage n'est pas configuré. */
    private final S3Client client;

    ObjectStorage(StorageProperties properties) {
        this.bucket = properties.bucket();
        this.client = properties.isConfigured() ? connect(properties) : null;
        if (client == null) {
            log.warn("Stockage S3 non configuré : les documents des avis sont indisponibles.");
        }
    }

    public void put(String key, String contentType, byte[] content) {
        call("Écriture de " + key, s3 -> s3.putObject(
                request -> request.bucket(bucket).key(key).contentType(contentType), RequestBody.fromBytes(content)));
    }

    /** Le flux est lu au fil de l'eau depuis le stockage : l'appelant doit le fermer. */
    public InputStream open(String key) {
        return call("Lecture de " + key, s3 -> s3.getObject(request -> request.bucket(bucket).key(key)));
    }

    @PreDestroy
    void close() {
        if (client != null) {
            client.close();
        }
    }

    private <T> T call(String operation, Function<S3Client, T> action) {
        if (client == null) {
            throw ApiException.unavailable("Le stockage des documents n'est pas configuré sur ce serveur.");
        }
        try {
            return action.apply(client);
        } catch (SdkException ex) {
            log.error("{} : échec du stockage S3", operation, ex);
            throw ApiException.unavailable("Le stockage des documents est momentanément indisponible. Réessayez.");
        }
    }

    private static S3Client connect(StorageProperties properties) {
        return S3Client.builder()
                .endpointOverride(properties.endpointUri())
                .region(Region.of(properties.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())))
                .forcePathStyle(true)
                // Sommes de contrôle propres à Amazon, que d'autres fournisseurs S3 refusent.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .httpClientBuilder(UrlConnectionHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(5))
                        .socketTimeout(Duration.ofSeconds(30)))
                .build();
    }
}
