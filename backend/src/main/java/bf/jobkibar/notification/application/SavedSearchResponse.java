package bf.jobkibar.notification.application;

import bf.jobkibar.notification.domain.SavedSearch;
import bf.jobkibar.recruitment.domain.NoticeType;
import bf.jobkibar.reference.application.PublicOrganizationResponse;
import bf.jobkibar.reference.domain.OrganizationSector;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Les critères portent les noms des paramètres de la recherche publique, sauf l'organisme, donné en entier. */
public record SavedSearchResponse(
        UUID id, String name, boolean alertEnabled, String q, List<String> country, List<String> category,
        List<NoticeType> type, List<OrganizationSector> sector, PublicOrganizationResponse organization,
        String educationLevel, String locality, Instant createdAt) {

    static SavedSearchResponse of(SavedSearch search) {
        return new SavedSearchResponse(search.getId(), search.getName(), search.isAlertEnabled(),
                search.getKeywords(), search.getCountries(), search.getCategories(), search.getTypes(), search.getSectors(),
                search.getOrganization() == null ? null : PublicOrganizationResponse.of(search.getOrganization()),
                search.getEducationLevel(), search.getLocality(), search.getCreatedAt());
    }
}
