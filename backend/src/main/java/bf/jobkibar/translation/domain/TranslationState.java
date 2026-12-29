package bf.jobkibar.translation.domain;

/** Seule une traduction {@link #VERIFIEE} est visible du public. */
public enum TranslationState {

    ABSENTE,
    /** Enregistrée, mais pas encore relue. */
    A_VERIFIER,
    VERIFIEE,
    /** Le texte original a changé depuis : à reprendre. */
    PERIMEE
}
