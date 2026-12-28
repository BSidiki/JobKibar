package bf.jobkibar.reference.infrastructure;

import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/** Filtres optionnels : un critère absent ne restreint pas le résultat. */
public final class ReferenceSpecifications {

    private static final char ESCAPE = '\\';

    private ReferenceSpecifications() {
    }

    /** Recherche insensible à la casse d'un fragment de texte dans l'un des attributs. */
    public static <T> Specification<T> containsText(String text, String... attributes) {
        if (!StringUtils.hasText(text)) {
            return Specification.unrestricted();
        }
        String pattern = "%" + escape(text.strip().toLowerCase(Locale.ROOT)) + "%";
        return Specification.anyOf(Arrays.stream(attributes)
                .map(attribute -> (Specification<T>) (root, query, cb) ->
                        cb.like(cb.lower(root.get(attribute)), pattern, ESCAPE))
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

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
