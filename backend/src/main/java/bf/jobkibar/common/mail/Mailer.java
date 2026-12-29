package bf.jobkibar.common.mail;

import bf.jobkibar.common.exception.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.mail.javamail.MimeMessagePreparator;
import org.springframework.stereotype.Component;

/** Envoie des e-mails en texte seul, sans image qui permettrait de suivre leur lecture. */
@Component
public class Mailer {

    private static final Logger log = LoggerFactory.getLogger(Mailer.class);
    /** Port où la connexion est chiffrée d'emblée ; sur les autres, elle le devient par STARTTLS. */
    private static final int IMPLICIT_TLS_PORT = 465;
    private static final String TIMEOUT_MILLIS = "8000";

    private final String from;
    /** Absent si l'envoi n'est pas configuré. */
    private final JavaMailSenderImpl sender;

    Mailer(MailProperties properties) {
        this.from = properties.from();
        this.sender = properties.isConfigured() ? connect(properties) : null;
        if (sender == null) {
            log.warn("Envoi d'e-mails non configuré : ni vérification d'adresse, ni mot de passe oublié, ni alerte.");
        }
    }

    public boolean isConfigured() {
        return sender != null;
    }

    /** Refuse d'emblée une opération qui ne pourrait pas aboutir. */
    public void requireConfigured() {
        if (sender == null) {
            throw ApiException.unavailable("L'envoi d'e-mails n'est pas configuré sur ce serveur.");
        }
    }

    /** Rend la main une fois le message accepté par le serveur SMTP. Ne pas appeler dans une transaction. */
    public void send(String to, String subject, String text) {
        send(to, subject, text, message -> { });
    }

    /**
     * Pour un message que la personne peut ne plus vouloir recevoir : sa messagerie lui propose alors d'arrêter.
     *
     * @param unsubscribeUrl adresse qui arrête les envois sur un simple POST (RFC 8058)
     */
    public void sendWithUnsubscribe(String to, String subject, String text, String unsubscribeUrl) {
        send(to, subject, text, message -> {
            message.setHeader("List-Unsubscribe", "<" + unsubscribeUrl + ">");
            message.setHeader("List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
        });
    }

    private void send(String to, String subject, String text, MimeMessagePreparator headers) {
        requireConfigured();
        try {
            sender.send(message -> {
                MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
                helper.setFrom(from);
                helper.setTo(to);
                helper.setSubject(subject);
                helper.setText(text);
                headers.prepare(message);
            });
        } catch (MailException ex) {
            log.error("Échec de l'envoi d'un e-mail", ex);
            throw ApiException.unavailable("L'e-mail n'a pas pu être envoyé. Réessayez dans quelques minutes.");
        }
    }

    private static JavaMailSenderImpl connect(MailProperties properties) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(properties.host());
        sender.setPort(properties.port());
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());
        Properties smtp = sender.getJavaMailProperties();
        if (!properties.username().isEmpty()) {
            sender.setUsername(properties.username());
            sender.setPassword(properties.password());
            smtp.put("mail.smtp.auth", "true");
        }
        smtp.put("mail.smtp.ssl.enable", String.valueOf(properties.port() == IMPLICIT_TLS_PORT));
        // Sans chiffrement, l'envoi échoue plutôt que d'exposer la clé et les codes.
        smtp.put("mail.smtp.starttls.enable", "true");
        smtp.put("mail.smtp.starttls.required", String.valueOf(properties.requiresTls()));
        smtp.put("mail.smtp.ssl.checkserveridentity", "true");
        smtp.put("mail.smtp.connectiontimeout", TIMEOUT_MILLIS);
        smtp.put("mail.smtp.timeout", TIMEOUT_MILLIS);
        smtp.put("mail.smtp.writetimeout", TIMEOUT_MILLIS);
        return sender;
    }
}
