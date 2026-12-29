package bf.jobkibar.common.mail;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Serveur SMTP. Adresse du serveur vide : aucun e-mail ne part, le reste de l'API fonctionne. Une configuration
 * incomplète empêche le démarrage.
 *
 * @param host par exemple {@code smtp-relay.brevo.com}
 * @param from expéditeur, par exemple {@code JobKibar <ne-pas-repondre@mondomaine.com>}
 */
@ConfigurationProperties("jobkibar.mail")
public record MailProperties(String host, int port, String username, String password, String from) {

    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1");

    public MailProperties {
        host = clean(host);
        username = clean(username);
        password = clean(password);
        from = clean(from);
        if (!host.isEmpty()) {
            if (!isAddress(from)) {
                throw new IllegalArgumentException("JOBKIBAR_MAIL_FROM doit contenir l'adresse de l'expéditeur, par "
                        + "exemple JobKibar <ne-pas-repondre@mondomaine.com>.");
            }
            if (username.isEmpty() != password.isEmpty()) {
                throw new IllegalArgumentException(
                        "Renseigner ensemble JOBKIBAR_MAIL_USERNAME et JOBKIBAR_MAIL_PASSWORD, ou aucun des deux.");
            }
            if (username.isEmpty() && !LOCAL_HOSTS.contains(host)) {
                throw new IllegalArgumentException(
                        "JOBKIBAR_MAIL_USERNAME et JOBKIBAR_MAIL_PASSWORD sont obligatoires avec un serveur distant.");
            }
        }
    }

    public boolean isConfigured() {
        return !host.isEmpty();
    }

    /** Un serveur distant doit chiffrer la connexion. La boîte de réception de développement ne le fait pas. */
    boolean requiresTls() {
        return !LOCAL_HOSTS.contains(host);
    }

    private static boolean isAddress(String value) {
        try {
            InternetAddress address = new InternetAddress(value, true);
            return address.getAddress().contains("@");
        } catch (AddressException ex) {
            return false;
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }

    /** Masque les identifiants : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "MailProperties[host=" + host + ", port=" + port + ", from=" + from + "]";
    }
}
