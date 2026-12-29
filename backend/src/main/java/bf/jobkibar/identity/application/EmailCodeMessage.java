package bf.jobkibar.identity.application;

import bf.jobkibar.identity.domain.EmailCode;
import bf.jobkibar.identity.domain.EmailCodePurpose;

/** Texte des e-mails qui portent un code. */
record EmailCodeMessage(String subject, String text) {

    static EmailCodeMessage of(EmailCodePurpose purpose, String language, String code) {
        boolean reset = purpose == EmailCodePurpose.PASSWORD_RESET;
        long minutes = EmailCode.LIFETIME.toMinutes();
        if ("en".equals(language)) {
            return new EmailCodeMessage(
                    reset ? "Your code to change your JobKibar password" : "Your code to verify your e-mail address",
                    """
                    Hello,

                    Enter this code in the JobKibar app to %s:

                    %s

                    It is valid for %d minutes. Never share it: JobKibar will never ask you for it.
                    If you did not request it, ignore this message; nothing will change.

                    JobKibar
                    """.formatted(reset ? "choose a new password" : "verify your e-mail address", code, minutes));
        }
        return new EmailCodeMessage(
                reset ? "Votre code pour changer de mot de passe JobKibar" : "Votre code pour vérifier votre adresse",
                """
                Bonjour,

                Saisissez ce code dans l'application JobKibar pour %s :

                %s

                Il est valable %d minutes. Ne le communiquez à personne : JobKibar ne vous le demandera jamais.
                Si vous n'avez rien demandé, ignorez ce message ; rien ne sera modifié.

                JobKibar
                """.formatted(reset ? "choisir un nouveau mot de passe" : "vérifier votre adresse e-mail",
                        code, minutes));
    }
}
