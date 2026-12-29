package bf.jobkibar.reference.application;

import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.OrganizationSector;
import java.time.Instant;
import java.util.UUID;

public record OrganizationResponse(
        UUID id, String name, String acronym, UUID countryId, String countryCode, String websiteUrl,
        OrganizationSector sector, boolean active, Instant createdAt, Instant updatedAt) {

    static OrganizationResponse of(Organization entity) {
        Country country = entity.getCountry();
        return new OrganizationResponse(entity.getId(), entity.getName(), entity.getAcronym(),
                country == null ? null : country.getId(), country == null ? null : country.getCode(),
                entity.getWebsiteUrl(), entity.getSector(), entity.isActive(), entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
