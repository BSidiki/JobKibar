package bf.jobkibar.recruitment.application;

import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.containsText;
import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.hasReference;
import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.hasReferenceCode;
import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.hasSectorIn;
import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.hasValueIn;
import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.isBetween;
import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.matchesEducationLevel;
import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.matchesKeywords;

import bf.jobkibar.recruitment.domain.NoticeType;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import bf.jobkibar.reference.domain.OrganizationSector;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Filtres communs à la consultation publique et à l'administration.
 *
 * @param q        mots-clés, tous exigés
 * @param country  codes des pays ; aucun code équivaut à tous les pays
 * @param category codes des catégories
 * @param sector   secteurs d'activité de l'organisme
 * @param educationLevel code d'un niveau (BEPC, LICENCE, etc.), reconnu sous ses écritures courantes, ou texte libre
 */
public record NoticeSearchCriteria(
        @Size(max = 100) String q,
        List<String> country,
        List<String> category,
        List<NoticeType> type,
        List<OrganizationSector> sector,
        UUID organizationId,
        @Size(max = 100) String educationLevel,
        @Size(max = 100) String locality,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate publishedFrom,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate publishedTo,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deadlineFrom,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deadlineTo) {

    /** Tous les avis de cet organisme. */
    public static NoticeSearchCriteria ofOrganization(UUID organizationId) {
        return new NoticeSearchCriteria(
                null, null, null, null, null, organizationId, null, null, null, null, null, null);
    }

    Specification<RecruitmentNotice> toSpecification() {
        return Specification.allOf(
                matchesKeywords(q),
                hasReferenceCode("country", country),
                hasReferenceCode("category", category),
                hasValueIn("type", type),
                hasSectorIn(sector),
                hasReference("organization", organizationId),
                matchesEducationLevel(educationLevel),
                containsText("locality", locality),
                isBetween("publicationDate", publishedFrom, publishedTo),
                isBetween("deadline", deadlineFrom, deadlineTo));
    }
}
