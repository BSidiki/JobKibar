package bf.jobkibar.reference.application;

import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.Source;
import java.time.Instant;
import java.util.UUID;

public record SourceResponse(
        UUID id, String name, String url, UUID countryId, String countryCode, UUID organizationId,
        String organizationName, boolean collectionAuthorized, boolean active, Instant createdAt, Instant updatedAt) {

    static SourceResponse of(Source entity) {
        Country country = entity.getCountry();
        Organization organization = entity.getOrganization();
        return new SourceResponse(entity.getId(), entity.getName(), entity.getUrl(),
                country == null ? null : country.getId(), country == null ? null : country.getCode(),
                organization == null ? null : organization.getId(),
                organization == null ? null : organization.getName(),
                entity.isCollectionAuthorized(), entity.isActive(), entity.getCreatedAt(), entity.getUpdatedAt());
    }
}
