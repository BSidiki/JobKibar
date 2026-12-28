package bf.jobkibar.reference.application;

import bf.jobkibar.reference.domain.Country;
import java.time.Instant;
import java.util.UUID;

/** Vue d'administration. */
public record CountryResponse(
        UUID id, String code, String nameFr, String nameEn, boolean active, Instant createdAt, Instant updatedAt) {

    static CountryResponse of(Country entity) {
        return new CountryResponse(entity.getId(), entity.getCode(), entity.getNameFr(), entity.getNameEn(),
                entity.isActive(), entity.getCreatedAt(), entity.getUpdatedAt());
    }
}
