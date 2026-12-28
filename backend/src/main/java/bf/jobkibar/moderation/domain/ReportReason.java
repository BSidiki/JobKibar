package bf.jobkibar.moderation.domain;

/** Ce qui est incorrect, selon le visiteur. */
public enum ReportReason {
    DATE_LIMITE,
    LIEN,
    /** Autre information de l'avis : lieu, niveau, nombre de postes, texte... */
    CONTENU,
    /** Offre retirée ou déjà pourvue. */
    OFFRE_CLOSE,
    FRAUDE,
    /** Exige une explication. */
    AUTRE
}
