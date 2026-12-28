package bf.jobkibar.common.api;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Limite le tri aux champs prévus : un tri libre permettrait de déduire des données non exposées. */
public final class SortRules {

    private SortRules() {
    }

    /** Ajoute l'identifiant en dernier critère, pour qu'un élément n'apparaisse jamais sur deux pages. */
    public static Pageable restrict(Pageable pageable, Set<String> allowed) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw ApiException.invalid(List.of(
                        new FieldViolation("sort", "UnknownProperty", "Critère de tri inconnu.")));
            }
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), pageable.getSort().and(Sort.by("id")));
    }
}
