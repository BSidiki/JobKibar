package bf.jobkibar.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bf.jobkibar.notification.application.AlertService;
import bf.jobkibar.support.IntegrationTest;
import bf.jobkibar.support.Mailbox;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Un passage de l'envoi des alertes, avec de vrais e-mails. La limite d'envoi des tests est de trois. */
class AlertIT extends IntegrationTest {

    private static final String SEARCHES = "/api/v1/candidate/saved-searches";

    private final String email = UUID.randomUUID() + "@test.jobkibar";

    @Autowired
    private AlertService alerts;
    @Autowired
    private Mailbox mailbox;

    private String bearer;

    @BeforeEach
    void prepare() throws Exception {
        forgetAlerts();
        bearer = verifiedCandidate(email);
    }

    @AfterEach
    void cleanUp() {
        forgetAlerts();
        deleteInsertedNotices();
    }

    @Test
    @DisplayName("Seuls les nouveaux avis qui répondent à la recherche sont annoncés, une seule fois")
    void announcesNewNoticesOnce() throws Exception {
        insertNotice("Comptable paru avant", "PUBLIE", "null");
        save(bearer, "Compta", "comptable", "fr");
        insertNotice("Comptable\nprincipal", "PUBLIE", "date '2099-01-15'");
        insertNotice("Chauffeur", "PUBLIE", "null");
        insertNotice("Comptable suspendu", "SUSPENDU", "null");
        insertNotice("Comptable expiré", "PUBLIE", "current_date - 1");

        assertThat(alerts.sendDue()).isEqualTo(1);
        assertThat(mailbox.textsFor(email)).singleElement().asString()
                .contains("--- Compta ---", "* Comptable principal\n", ", Burkina Faso\n",
                        "Date limite : 15 janvier 2099")
                .doesNotContain("paru avant", "Chauffeur", "suspendu", "expiré");
        assertThat(mailbox.lastHeaderFor(email, "Subject")).isEqualTo("Un nouvel avis pour vous sur JobKibar");

        nextDay();
        assertThat(alerts.sendDue()).isZero();
        // Remis en ligne après une correction, le même avis n'est pas annoncé de nouveau.
        jdbc.update("update recruitment_notice set published_at = now() where title like 'Comptable%principal'");
        nextDay();
        assertThat(alerts.sendDue()).isZero();
        insertNotice("Aide-comptable", "PUBLIE", "null");
        assertThat(alerts.sendDue()).as("déjà traité aujourd'hui").isZero();
        nextDay();
        assertThat(alerts.sendDue()).isEqualTo(1);
        assertThat(mailbox.textsFor(email).getFirst()).contains("Aide-comptable").doesNotContain("principal");
    }

    @Test
    @DisplayName("Le lien de l'e-mail et celui de la messagerie arrêtent les alertes")
    void stopsFromEmail() throws Exception {
        save(bearer, "Compta", "comptable", "en");
        insertNotice("Comptable", "PUBLIE", "date '2099-01-15'");
        assertThat(alerts.sendDue()).isEqualTo(1);
        String text = mailbox.textsFor(email).getFirst();
        assertThat(text).contains("Deadline: 15 January 2099", "Stop all alerts: https://jobkibar.test/api/v1/");
        String header = mailbox.lastHeaderFor(email, "List-Unsubscribe");
        String link = header.substring(1, header.length() - 1);
        assertThat(text).contains(link);
        assertThat(mailbox.lastHeaderFor(email, "List-Unsubscribe-Post")).isEqualTo("List-Unsubscribe=One-Click");

        mvc.perform(post(link.replace("https://jobkibar.test", ""))).andExpect(status().isOk());
        insertNotice("Comptable", "PUBLIE", "null");
        nextDay();
        assertThat(alerts.sendDue()).isZero();
    }

    @Test
    @DisplayName("Une adresse non vérifiée ne reçoit rien ; les avis l'attendent jusqu'à sa vérification")
    void waitsForVerification() throws Exception {
        String unverified = UUID.randomUUID() + "@test.jobkibar";
        save("Bearer " + read(register(unverified, ADMIN_PASSWORD), "$.accessToken"), "Compta", "comptable", "fr");
        insertNotice("Comptable", "PUBLIE", "null");
        assertThat(alerts.sendDue()).isZero();
        verify(unverified);
        assertThat(alerts.sendDue()).isEqualTo(1);

        jdbc.update("update app_user set enabled = false where email = ?", unverified);
        insertNotice("Comptable", "PUBLIE", "null");
        nextDay();
        assertThat(alerts.sendDue()).isZero();
        assertThat(mailbox.textsFor(unverified)).hasSize(1);
    }

    @Test
    @DisplayName("Un seul e-mail pour plusieurs recherches, sans répéter un avis ; au-delà de dix, le reste est compté")
    void groupsSearches() throws Exception {
        save(bearer, "Compta", "comptable", "fr");
        save(bearer, "Banque", "banque", "fr");
        insertNotice("Comptable de banque", "PUBLIE", "null");
        for (int i = 0; i < 11; i++) {
            insertNotice("Caissier banque " + i, "PUBLIE", "null");
        }
        assertThat(alerts.sendDue()).isEqualTo(1);
        String text = mailbox.textsFor(email).getFirst();
        assertThat(text).containsOnlyOnce("Comptable de banque").contains("--- Banque ---", "Caissier banque 10")
                .contains("+ 1 autre dans l'application").doesNotContain("Caissier banque 0\n");
        nextDay();
        assertThat(alerts.sendDue()).as("l'avis non cité ne revient pas").isZero();
    }

    @Test
    @DisplayName("Couper puis réactiver une alerte n'annonce pas les avis parus entre-temps")
    void resumesFromNow() throws Exception {
        String id = save(bearer, "Compta", "comptable", "fr");
        setAlert(id, false);
        insertNotice("Comptable", "PUBLIE", "null");
        assertThat(alerts.sendDue()).isZero();
        setAlert(id, true);
        assertThat(alerts.sendDue()).isZero();
    }

    @Test
    @DisplayName("La limite d'envoi reporte les candidats restants, servis en premier la fois suivante")
    void respectsLimit() throws Exception {
        save(bearer, "Compta", "comptable", "fr");
        String[] others = new String[3];
        for (int i = 0; i < others.length; i++) {
            others[i] = UUID.randomUUID() + "@test.jobkibar";
            save(verifiedCandidate(others[i]), "Compta", "comptable", "fr");
        }
        insertNotice("Comptable", "PUBLIE", "null");
        assertThat(alerts.sendDue()).isEqualTo(3);
        assertThat(alerts.sendDue()).isZero();
        nextDay();
        assertThat(alerts.sendDue()).isEqualTo(1);
        assertThat(mailbox.textsFor(email)).hasSize(1);
        for (String other : others) {
            assertThat(mailbox.textsFor(other)).hasSize(1);
        }
    }

    @Test
    @DisplayName("Un titre traduit et relu est annoncé dans la langue du candidat")
    void prefersTranslatedTitle() throws Exception {
        save(bearer, "Compta", "comptable", "en");
        String id = insertNotice("Comptable", "PUBLIE", "null");
        jdbc.update("""
                insert into notice_translation (notice_id, language, title, description, original_fingerprint,
                    verified_by, verified_at)
                select id, 'EN', 'Accountant', 'Text', notice_fingerprint(language, title, description),
                    (select id from app_user where account_type = 'ADMIN' limit 1), now()
                from recruitment_notice where id = ?::uuid""", id);
        try {
            assertThat(alerts.sendDue()).isEqualTo(1);
            assertThat(mailbox.textsFor(email).getFirst()).contains("* Accountant (translated title)");
        } finally {
            jdbc.update("delete from notice_translation where notice_id = ?::uuid", id);
        }
    }

    @Test
    @DisplayName("Un abonné Premium est prévenu plus souvent, et chacun de ses e-mails compte dans la limite")
    void announcesSoonerToSubscribers() throws Exception {
        save(bearer, "Compta", "comptable", "fr");
        String free = UUID.randomUUID() + "@test.jobkibar";
        save(verifiedCandidate(free), "Compta", "comptable", "fr");
        makePremium(email);
        insertNotice("Comptable", "PUBLIE", "null");
        assertThat(alerts.sendDue()).isEqualTo(2);

        insertNotice("Comptable", "PUBLIE", "null");
        assertThat(alerts.sendDue()).isZero();
        jdbc.update("update alert_recipient set last_checked_at = last_checked_at - interval '5 hours'");
        assertThat(alerts.sendDue()).isEqualTo(1);
        assertThat(mailbox.textsFor(email)).hasSize(2);
        assertThat(mailbox.textsFor(free)).hasSize(1);

        insertNotice("Comptable", "PUBLIE", "null");
        jdbc.update("update alert_recipient set last_checked_at = last_checked_at - interval '5 hours'");
        assertThat(alerts.sendDue()).as("limite de trois e-mails atteinte").isZero();
    }

    @Test
    @DisplayName("Le rythme choisi espace les e-mails, même pour un abonné, et les sortes coupées n'y sont pas")
    void followsPreferences() throws Exception {
        save(bearer, "Compta", "comptable", "fr");
        makePremium(email);
        jdbc.update("update alert_recipient set alert_frequency = 'HEBDOMADAIRE', muted_types = '{STAGE}'");
        jdbc.update("update recruitment_notice set notice_type = 'STAGE' where id = ?",
                UUID.fromString(insertNotice("Stage comptable", "PUBLIE", "null")));
        assertThat(alerts.sendDue()).isZero();
        jdbc.update("update alert_recipient set last_checked_at = null");
        jdbc.update("update recruitment_notice set notice_type = 'CDD' where id = ?",
                UUID.fromString(insertNotice("Comptable", "PUBLIE", "null")));
        assertThat(alerts.sendDue()).isEqualTo(1);
        assertThat(mailbox.textsFor(email).getLast()).doesNotContain("Stage comptable");

        jdbc.update("update recruitment_notice set notice_type = 'CDD' where id = ?",
                UUID.fromString(insertNotice("Aide-comptable", "PUBLIE", "null")));
        jdbc.update("update alert_recipient set last_checked_at = last_checked_at - interval '6 days'");
        assertThat(alerts.sendDue()).isZero();
        jdbc.update("update alert_recipient set last_checked_at = last_checked_at - interval '1 day'");
        assertThat(alerts.sendDue()).isEqualTo(1);
    }

    private String save(String owner, String name, String keywords, String language) throws Exception {
        return read(call(json(post(SEARCHES), """
                {"name": "%s", "alertEnabled": true, "q": "%s", "language": "%s"}""".formatted(name, keywords, language)),
                owner).andExpect(status().isCreated()), "$.id");
    }

    private void setAlert(String id, boolean enabled) throws Exception {
        call(json(put(SEARCHES + "/" + id), "{\"name\": \"Compta\", \"alertEnabled\": " + enabled + "}"), bearer)
                .andExpect(status().isOk());
        call(get(SEARCHES), bearer).andExpect(status().isOk());
    }

    private String verifiedCandidate(String address) throws Exception {
        String opened = "Bearer " + read(register(address, ADMIN_PASSWORD).andExpect(status().isCreated()),
                "$.accessToken");
        verify(address);
        return opened;
    }

    private void verify(String address) {
        jdbc.update("update app_user set email_verified_at = now() where email = ?", address);
    }

    /** Fait comme si le dernier passage datait de la veille. */
    private void nextDay() {
        jdbc.update("update alert_recipient set last_checked_at = last_checked_at - interval '1 day', "
                + "last_sent_at = last_sent_at - interval '1 day'");
        jdbc.update("update alerted_notice set sent_at = sent_at - interval '1 day'");
    }

    /** Les alertes des autres classes compteraient dans la limite d'envoi. */
    private void forgetAlerts() {
        jdbc.update("delete from saved_search");
        jdbc.update("delete from alert_recipient");
        jdbc.update("delete from alerted_notice");
    }
}
