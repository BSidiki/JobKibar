package bf.jobkibar.recruitment.domain;

import bf.jobkibar.reference.domain.Category;
import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.Source;
import java.time.LocalDate;

/** Contenu saisi d'un avis. Une valeur nulle signifie « non renseigné », jamais une valeur supposée. */
public record NoticeContent(
        String title, String description, NoticeLanguage language, Organization organization, Country country,
        Category category, Source source, String sourceUrl, LocalDate publicationDate, NoticeType type,
        LocalDate deadline, Integer positionCount, String educationLevel, String locality, String applicationUrl) {

    public NoticeContent {
        title = title.strip();
        description = blankToNull(description);
        educationLevel = blankToNull(educationLevel);
        locality = blankToNull(locality);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
