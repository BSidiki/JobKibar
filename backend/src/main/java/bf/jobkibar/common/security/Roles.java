package bf.jobkibar.common.security;

/** Codes des rôles, identiques à ceux de la table {@code app_role}, et règles d'accès associées. */
public final class Roles {

    public static final String SUPER_ADMIN = "SUPER_ADMIN";
    public static final String ADMIN_RECRUITMENT = "ADMIN_RECRUITMENT";
    public static final String ADMIN_COMMERCIAL = "ADMIN_COMMERCIAL";

    /** Expressions pour {@code @PreAuthorize}. */
    public static final String IS_SUPER_ADMIN = "hasRole('" + SUPER_ADMIN + "')";
    public static final String CAN_MANAGE_RECRUITMENT =
            "hasAnyRole('" + SUPER_ADMIN + "', '" + ADMIN_RECRUITMENT + "')";

    private Roles() {
    }
}
