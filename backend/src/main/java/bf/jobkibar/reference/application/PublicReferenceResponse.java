package bf.jobkibar.reference.application;

import bf.jobkibar.reference.domain.Category;
import bf.jobkibar.reference.domain.Country;

/** Vue publique d'un pays ou d'une catégorie, sans donnée d'administration. */
public record PublicReferenceResponse(String code, String nameFr, String nameEn) {

    public static PublicReferenceResponse of(Country entity) {
        return new PublicReferenceResponse(entity.getCode(), entity.getNameFr(), entity.getNameEn());
    }

    public static PublicReferenceResponse of(Category entity) {
        return new PublicReferenceResponse(entity.getCode(), entity.getNameFr(), entity.getNameEn());
    }
}
