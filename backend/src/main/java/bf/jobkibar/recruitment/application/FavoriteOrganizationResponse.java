package bf.jobkibar.recruitment.application;

import bf.jobkibar.recruitment.domain.FavoriteOrganization;
import bf.jobkibar.reference.application.PublicOrganizationResponse;
import bf.jobkibar.reference.application.PublicReferenceResponse;
import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.OrganizationSector;
import java.time.Instant;

/**
 * @param country     absent pour un organisme régional ou international
 * @param sector      absent s'il n'est pas renseigné
 * @param openNotices nombre d'avis que le public peut consulter
 */
public record FavoriteOrganizationResponse(PublicOrganizationResponse organization, PublicReferenceResponse country,
        OrganizationSector sector, long openNotices, Instant addedAt) {

    static FavoriteOrganizationResponse of(FavoriteOrganization favorite, long openNotices) {
        Organization organization = favorite.getOrganization();
        return new FavoriteOrganizationResponse(PublicOrganizationResponse.of(organization),
                organization.getCountry() == null ? null : PublicReferenceResponse.of(organization.getCountry()),
                organization.getSector(), openNotices, favorite.getCreatedAt());
    }
}
