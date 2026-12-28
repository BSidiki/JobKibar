package bf.jobkibar.common.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Clé d'accès du collecteur externe. Sans clé, la collecte est fermée ; une clé trop courte empêche le démarrage. */
@ConfigurationProperties("jobkibar.collection")
public record CollectorProperties(String key) {

    private static final int MIN_KEY_BYTES = 32;

    public CollectorProperties {
        key = key == null || key.isBlank() ? null : key.strip();
        if (key != null && key.getBytes(StandardCharsets.UTF_8).length < MIN_KEY_BYTES) {
            throw new IllegalArgumentException("JOBKIBAR_COLLECTOR_KEY doit contenir au moins " + MIN_KEY_BYTES
                    + " caractères aléatoires, ou rester vide pour fermer la collecte.");
        }
    }

    /** Comparaison à durée constante, pour ne rien révéler de la clé. */
    boolean accepts(String candidate) {
        return key != null && MessageDigest.isEqual(
                key.getBytes(StandardCharsets.UTF_8), candidate.getBytes(StandardCharsets.UTF_8));
    }

    /** Masque la clé : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "CollectorProperties[enabled=" + (key != null) + "]";
    }
}
