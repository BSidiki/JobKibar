package bf.jobkibar.common.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MailerTest {

    private static final String FROM = "JobKibar <ne-pas-repondre@exemple.test>";

    @Test
    @DisplayName("Sans serveur SMTP, l'API démarre mais refuse les opérations qui envoient un e-mail")
    void closedWhenEmpty() {
        MailProperties empty = new MailProperties(" ", 587, null, "", "");
        assertThat(empty.isConfigured()).isFalse();
        assertThatExceptionOfType(ApiException.class).isThrownBy(new Mailer(empty)::requireConfigured)
                .satisfies(ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
    }

    @Test
    void refusesIncompleteConfiguration() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MailProperties("smtp.exemple.test", 587, "compte", "cle", "JobKibar"))
                .withMessageContaining("JOBKIBAR_MAIL_FROM");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MailProperties("smtp.exemple.test", 587, "compte", "", FROM))
                .withMessageContaining("JOBKIBAR_MAIL_PASSWORD");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MailProperties("smtp.exemple.test", 587, "", "", FROM))
                .withMessageContaining("serveur distant");
    }

    @Test
    void neverPrintsCredentials() {
        assertThat(new MailProperties("smtp.exemple.test", 587, "compte-abc", "cle-xyz", FROM).toString())
                .doesNotContain("compte-abc", "cle-xyz");
    }

    @Test
    @DisplayName("Un serveur injoignable donne une erreur prévue, pas une erreur interne")
    void reportsUnreachableServer() {
        assertUnavailable(new Mailer(new MailProperties("localhost", 1, "", "", FROM)));
    }

    @Test
    @DisplayName("Un serveur distant qui ne chiffre pas ne reçoit ni identifiant ni message")
    void refusesUnencryptedRemoteServer() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.2"))) {
            CompletableFuture<String> received = CompletableFuture.supplyAsync(() -> plainSmtp(server));
            assertUnavailable(new Mailer(
                    new MailProperties("127.0.0.2", server.getLocalPort(), "compte", "cle", FROM)));
            assertThat(received.get()).contains("EHLO").doesNotContain("AUTH", "MAIL");
        }
    }

    private static void assertUnavailable(Mailer mailer) {
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> mailer.send("awa@exemple.test", "Sujet", "Texte"))
                .satisfies(ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
    }

    /** Serveur SMTP minimal, sans STARTTLS. Renvoie toutes les commandes reçues. */
    private static String plainSmtp(ServerSocket server) {
        StringBuilder commands = new StringBuilder();
        try (Socket socket = server.accept()) {
            var in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            var out = socket.getOutputStream();
            out.write("220 test\r\n".getBytes(StandardCharsets.US_ASCII));
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                commands.append(line).append('\n');
                String reply = line.startsWith("EHLO") ? "250-test\r\n250 AUTH LOGIN PLAIN\r\n" : "250 OK\r\n";
                out.write(reply.getBytes(StandardCharsets.US_ASCII));
            }
        } catch (IOException ex) {
            // Le client a raccroché.
        }
        return commands.toString();
    }
}
