package bf.jobkibar.reference.application;

import bf.jobkibar.reference.domain.Category;
import java.time.Instant;
import java.util.UUID;

/** Vue d'administration. */
public record CategoryResponse(
        UUID id, String code, String nameFr, String nameEn, boolean active, Instant createdAt, Instant updatedAt) {

    static CategoryResponse of(Category entity) {
        return new CategoryResponse(entity.getId(), entity.getCode(), entity.getNameFr(), entity.getNameEn(),
                entity.isActive(), entity.getCreatedAt(), entity.getUpdatedAt());
    }
}
