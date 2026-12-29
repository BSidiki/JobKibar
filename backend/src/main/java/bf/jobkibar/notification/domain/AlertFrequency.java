package bf.jobkibar.notification.domain;

/** Rythme des e-mails d'alerte choisi par un candidat. */
public enum AlertFrequency {
    /** Aussi souvent que l'abonnement le permet : plusieurs fois par jour avec Premium, sinon chaque jour. */
    IMMEDIATE,
    QUOTIDIENNE,
    HEBDOMADAIRE
}
