package bf.jobkibar.moderation.domain;

public enum ReportStatus {
    A_TRAITER,
    /** Signalement fondé : l'avis a été corrigé ou retiré. */
    CORRIGE,
    /** Signalement infondé ou inexploitable. */
    SANS_SUITE
}
