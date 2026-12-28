package bf.jobkibar.reference.application;

import bf.jobkibar.reference.domain.Organization;
import java.util.UUID;

/** Vue publique d'un organisme. L'identifiant sert à filtrer les avis. */
public record PublicOrganizationResponse(UUID id, String name, String acronym) {

    public static PublicOrganizationResponse of(Organization entity) {
        return new PublicOrganizationResponse(entity.getId(), entity.getName(), entity.getAcronym());
    }
}
