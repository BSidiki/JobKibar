package bf.jobkibar.identity.infrastructure;

import bf.jobkibar.identity.domain.AccountType;
import bf.jobkibar.identity.domain.AppRole;
import bf.jobkibar.identity.domain.AppUser;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/** Filtres optionnels : un critère absent ne restreint pas le résultat. */
public final class UserSpecifications {

    private static final char ESCAPE = '\\';

    private UserSpecifications() {
    }

    public static Specification<AppUser> hasType(AccountType type) {
        return (root, query, cb) -> cb.equal(root.get("type"), type);
    }

    /** Fragment du nom ou de l'e-mail, sans tenir compte de la casse ni des accents. */
    public static Specification<AppUser> matches(String text) {
        if (!StringUtils.hasText(text)) {
            return Specification.unrestricted();
        }
        String escaped = text.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return (root, query, cb) -> {
            Expression<String> pattern = normalized(cb, cb.literal("%" + escaped + "%"));
            return cb.or(
                    cb.like(normalized(cb, root.get("fullName")), pattern, ESCAPE),
                    cb.like(normalized(cb, root.get("email")), pattern, ESCAPE));
        };
    }

    public static Specification<AppUser> hasRole(String code) {
        if (!StringUtils.hasText(code)) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> {
            Subquery<Integer> holder = query.subquery(Integer.class);
            Join<AppUser, AppRole> role = holder.correlate(root).join("roles");
            return cb.exists(holder.select(cb.literal(1)).where(cb.equal(role.get("code"), code)));
        };
    }

    public static Specification<AppUser> isEnabled(Boolean enabled) {
        return enabled == null
                ? Specification.unrestricted()
                : (root, query, cb) -> cb.equal(root.get("enabled"), enabled);
    }

    private static Expression<String> normalized(CriteriaBuilder cb, Expression<String> text) {
        return cb.function("normalize_search", String.class, text);
    }
}
