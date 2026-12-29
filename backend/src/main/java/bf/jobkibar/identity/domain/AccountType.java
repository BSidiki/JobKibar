package bf.jobkibar.identity.domain;

/** Sorte de compte. Une même adresse e-mail peut avoir un compte de chaque sorte, sans aucun lien entre eux. */
public enum AccountType {

    /** Créé par un SUPER_ADMIN, avec des rôles. */
    ADMIN,
    /** Créé par la personne elle-même dans l'application, sans aucun rôle administratif. */
    CANDIDATE
}
