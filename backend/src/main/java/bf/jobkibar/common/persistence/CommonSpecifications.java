package bf.jobkibar.common.persistence;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/** Filtres optionnels : un critère absent ne restreint pas le résultat. */
public final class CommonSpecifications {

    private static final char ESCAPE = '\\';

    private CommonSpecifications() {
    }

    /** Recherche d'un fragment de texte dans l'un des attributs, sans tenir compte de la casse ni des accents. */
    public static <T> Specification<T> containsText(String text, String... attributes) {
        if (!StringUtils.hasText(text)) {
            return Specification.unrestricted();
        }
        String pattern = "%" + escape(text.strip()) + "%";
        return Specification.anyOf(Arrays.stream(attributes)
                .map(attribute -> (Specification<T>) (root, query, cb) ->
                        cb.like(normalized(cb, root.get(attribute)), normalized(cb, cb.literal(pattern)), ESCAPE))
                .toList());
    }

    /** Égalité sur l'identifiant d'une association. */
    public static <T> Specification<T> hasReference(String association, UUID id) {
        return id == null
                ? Specification.unrestricted()
                : (root, query, cb) -> cb.equal(root.get(association).get("id"), id);
    }

    public static <T> Specification<T> hasValue(String attribute, Boolean value) {
        return value == null
                ? Specification.unrestricted()
                : (root, query, cb) -> cb.equal(root.get(attribute), value);
    }

    private static Expression<String> normalized(CriteriaBuilder cb, Expression<String> text) {
        return cb.function("normalize_search", String.class, text);
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
