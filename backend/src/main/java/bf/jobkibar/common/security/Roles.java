package bf.jobkibar.common.security;

/** Codes des rôles administratifs, identiques à ceux de la table {@code app_role}, et règles d'accès associées. */
public final class Roles {

    public static final String SUPER_ADMIN = "SUPER_ADMIN";
    public static final String ADMIN_RECRUITMENT = "ADMIN_RECRUITMENT";
    public static final String ADMIN_COMMERCIAL = "ADMIN_COMMERCIAL";

    /** Porté par le jeton de tout compte candidat. Absent de {@code app_role} : il ne s'attribue pas. */
    public static final String CANDIDATE = "CANDIDATE";

    /** Expressions pour {@code @PreAuthorize}. */
    public static final String IS_SUPER_ADMIN = "hasRole('" + SUPER_ADMIN + "')";
    public static final String CAN_MANAGE_RECRUITMENT =
            "hasAnyRole('" + SUPER_ADMIN + "', '" + ADMIN_RECRUITMENT + "')";

    public static final String CAN_MANAGE_PREMIUM =
            "hasAnyRole('" + SUPER_ADMIN + "', '" + ADMIN_COMMERCIAL + "')";

    public static final String CAN_MANAGE_ADVERTISING =
            "hasAnyRole('" + SUPER_ADMIN + "', '" + ADMIN_COMMERCIAL + "')";

    public static final String IS_CANDIDATE = "hasRole('" + CANDIDATE + "')";

    private Roles() {
    }
}
