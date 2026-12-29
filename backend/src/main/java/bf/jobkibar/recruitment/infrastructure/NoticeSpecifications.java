package bf.jobkibar.recruitment.infrastructure;

import bf.jobkibar.recruitment.domain.EducationLevel;
import bf.jobkibar.recruitment.domain.NoticeStatus;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import bf.jobkibar.reference.domain.OrganizationSector;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/** Filtres optionnels : un critère absent ne restreint pas le résultat. */
public final class NoticeSpecifications {

    private static final char ESCAPE = '\\';
    private static final List<String> REQUIRED = List.of("description", "language", "organization", "country",
            "category", "source", "sourceUrl", "publicationDate");

    private NoticeSpecifications() {
    }

    /** Publié et encore ouvert, même si l'expiration automatique n'est pas encore passée. */
    public static Specification<RecruitmentNotice> visibleToPublic(LocalDate today) {
        return Specification.allOf(
                hasValueIn("status", List.of(NoticeStatus.PUBLIE)),
                (root, query, cb) -> cb.or(
                        cb.isNull(root.get("deadline")), cb.greaterThanOrEqualTo(root.get("deadline"), today)));
    }

    /**
     * Chaque mot doit figurer dans le titre, la localité, la description, la traduction visible du public, ou le nom
     * ou le sigle de l'organisme, sans tenir compte de la casse ni des accents.
     */
    public static Specification<RecruitmentNotice> matchesKeywords(String text) {
        if (!StringUtils.hasText(text)) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> {
            Path<?> organization = root.join("organization", JoinType.LEFT);
            Expression<String> translation =
                    cb.function("notice_translation_search_text", String.class, root.get("id"));
            return cb.and(Arrays.stream(text.strip().split("\\s+"))
                    .map(word -> cb.or(
                            contains(cb, root.get("searchText"), word),
                            contains(cb, translation, word),
                            contains(cb, normalized(cb, organization.get("name")), word),
                            contains(cb, normalized(cb, organization.get("acronym")), word)))
                    .toArray(Predicate[]::new));
        };
    }

    /** Fragment de texte, sans tenir compte de la casse ni des accents. */
    public static Specification<RecruitmentNotice> containsText(String attribute, String text) {
        return StringUtils.hasText(text)
                ? (root, query, cb) -> contains(cb, normalized(cb, root.get(attribute)), text.strip())
                : Specification.unrestricted();
    }

    /** Code d'un {@link EducationLevel}, reconnu sous ses écritures courantes, ou texte libre. */
    public static Specification<RecruitmentNotice> matchesEducationLevel(String level) {
        return EducationLevel.fromCode(level)
                .<Specification<RecruitmentNotice>>map(known -> (root, query, cb) -> cb.isTrue(cb.function(
                        "regexp_like", Boolean.class, normalized(cb, root.get("educationLevel")),
                        cb.literal(known.pattern()))))
                .orElseGet(() -> containsText("educationLevel", level));
    }

    /** Un organisme dont le secteur n'est pas renseigné ne répond à aucun secteur. */
    public static Specification<RecruitmentNotice> hasSectorIn(Collection<OrganizationSector> sectors) {
        return sectors == null || sectors.isEmpty()
                ? Specification.unrestricted()
                : (root, query, cb) -> root.join("organization", JoinType.LEFT).get("sector").in(sectors);
    }

    /** Mis en ligne après cette date. */
    public static Specification<RecruitmentNotice> publishedAfter(Instant since) {
        return (root, query, cb) -> cb.greaterThan(root.get("publishedAt"), since);
    }

    /** Ne filtre rien : place d'abord les avis dont le titre contient tous les mots, puis les plus récents. */
    public static Specification<RecruitmentNotice> titleMatchesFirst(String text) {
        return (root, query, cb) -> {
            // La requête qui compte les résultats n'admet pas de tri.
            if (query != null && query.getResultType() != Long.class && query.getResultType() != long.class) {
                List<Order> orders = new ArrayList<>();
                if (StringUtils.hasText(text)) {
                    Predicate inTitle = cb.and(Arrays.stream(text.strip().split("\\s+"))
                            .map(word -> contains(cb, normalized(cb, root.get("title")), word))
                            .toArray(Predicate[]::new));
                    orders.add(cb.asc(cb.selectCase().when(inTitle, 0).otherwise(1)));
                }
                orders.add(cb.desc(root.get("publishedAt")));
                orders.add(cb.asc(root.get("id")));
                query.orderBy(orders);
            }
            return cb.conjunction();
        };
    }

    public static Specification<RecruitmentNotice> hasValueIn(String attribute, Collection<?> values) {
        return values == null || values.isEmpty()
                ? Specification.unrestricted()
                : (root, query, cb) -> root.get(attribute).in(values);
    }

    /** Vrai : avis déposés par la collecte. Faux : avis saisis à la main. */
    public static Specification<RecruitmentNotice> isCollected(Boolean collected) {
        return collected == null
                ? Specification.unrestricted()
                : (root, query, cb) -> {
                    Path<?> collectedAt = root.get("collected").get("collectedAt");
                    return collected ? cb.isNotNull(collectedAt) : cb.isNull(collectedAt);
                };
    }

    /** Vrai : aucune information obligatoire ne manque, comme dans {@link RecruitmentNotice#missingFields}. */
    public static Specification<RecruitmentNotice> isComplete(Boolean complete) {
        if (complete == null) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> {
            Predicate filled = cb.and(REQUIRED.stream()
                    .map(attribute -> cb.isNotNull(root.get(attribute))).toArray(Predicate[]::new));
            return complete ? filled : cb.not(filled);
        };
    }

    public static Specification<RecruitmentNotice> hasReference(String association, UUID id) {
        return id == null
                ? Specification.unrestricted()
                : (root, query, cb) -> cb.equal(root.get(association).get("id"), id);
    }

    public static Specification<RecruitmentNotice> hasReferenceCode(String association, Collection<String> codes) {
        return codes == null || codes.isEmpty()
                ? Specification.unrestricted()
                : (root, query, cb) -> root.get(association).get("code").in(codes);
    }

    /** Bornes incluses. Une date non communiquée ne répond à aucune borne. */
    public static Specification<RecruitmentNotice> isBetween(String attribute, LocalDate from, LocalDate to) {
        Specification<RecruitmentNotice> lower = from == null
                ? Specification.unrestricted()
                : (root, query, cb) -> cb.greaterThanOrEqualTo(root.get(attribute), from);
        Specification<RecruitmentNotice> upper = to == null
                ? Specification.unrestricted()
                : (root, query, cb) -> cb.lessThanOrEqualTo(root.get(attribute), to);
        return lower.and(upper);
    }

    private static Predicate contains(CriteriaBuilder cb, Expression<String> normalizedText, String fragment) {
        String escaped = fragment.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return cb.like(normalizedText, normalized(cb, cb.literal("%" + escaped + "%")), ESCAPE);
    }

    private static Expression<String> normalized(CriteriaBuilder cb, Expression<String> text) {
        return cb.function("normalize_search", String.class, text);
    }
}
