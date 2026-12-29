package bf.jobkibar.reporting.application;

public enum SubscriptionState {
    ACTIF,
    /** Payé, commence à la fin de la période en cours. */
    A_VENIR,
    /** Paiement en cours de vérification. */
    EN_ATTENTE,
    EXPIRE,
    /** Paiement refusé ou abandonné. */
    NON_PAYE
}
