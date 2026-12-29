package bf.jobkibar.notification.application;

import bf.jobkibar.recruitment.application.PublicNoticeSummary;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Texte de l'e-mail d'alerte. Les titres viennent des avis : ils sont ramenés à une seule ligne. */
record AlertMessage(String subject, String text) {

    static AlertMessage of(AlertDigest digest, String language, String unsubscribeUrl) {
        boolean english = "en".equals(language);
        boolean single = digest.sections().size() == 1 && digest.sections().getFirst().others() == 0
                && digest.noticeIds().size() == 1;
        StringBuilder text = new StringBuilder(english
                ? "Hello,\n\nNew notices match your saved searches.\n"
                : "Bonjour,\n\nDe nouveaux avis répondent à vos recherches enregistrées.\n");
        for (AlertDigest.Section section : digest.sections()) {
            text.append("\n--- ").append(oneLine(section.searchName())).append(" ---\n");
            section.notices().forEach(notice -> append(text, notice, english));
            if (section.others() > 0) {
                text.append("\n+ ").append(section.others()).append(english ? " more in the app\n"
                        : section.others() == 1 ? " autre dans l'application\n" : " autres dans l'application\n");
            }
        }
        text.append((english ? """

                To read them, open the JobKibar app, then "My searches".

                You receive this e-mail, at most once a day, because you turned on alerts in JobKibar.
                Stop all alerts: %s

                JobKibar
                """ : """

                Pour les lire, ouvrez l'application JobKibar, puis « Mes recherches ».

                Vous recevez cet e-mail, une fois par jour au plus, car vous avez activé des alertes dans JobKibar.
                Arrêter toutes les alertes : %s

                JobKibar
                """).formatted(unsubscribeUrl));
        String subject;
        if (english) {
            subject = single ? "A new notice for you on JobKibar" : "New notices for you on JobKibar";
        } else {
            subject = single ? "Un nouvel avis pour vous sur JobKibar" : "De nouveaux avis pour vous sur JobKibar";
        }
        return new AlertMessage(subject, text.toString());
    }

    private static void append(StringBuilder text, PublicNoticeSummary notice, boolean english) {
        boolean translated = notice.translation() != null
                && notice.translation().language().name().equals(english ? "EN" : "FR");
        text.append("\n* ").append(oneLine(translated ? notice.translation().title() : notice.title()));
        if (translated) {
            text.append(english ? " (translated title)" : " (titre traduit)");
        }
        text.append("\n  ").append(oneLine(notice.organization().name())).append(", ")
                .append(english ? notice.country().nameEn() : notice.country().nameFr()).append('\n');
        if (notice.deadline() != null) {
            DateTimeFormatter format =
                    DateTimeFormatter.ofPattern("d MMMM yyyy", english ? Locale.ENGLISH : Locale.FRENCH);
            text.append(english ? "  Deadline: " : "  Date limite : ")
                    .append(format.format(notice.deadline())).append('\n');
        }
    }

    private static String oneLine(String value) {
        return value.strip().replaceAll("\\s+", " ");
    }
}
