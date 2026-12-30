package bf.jobkibar.collection.application;

import bf.jobkibar.reference.domain.Organization;
import bf.jobkibar.reference.domain.Source;
import java.util.List;
import java.util.UUID;

/**
 * Ce que l'import fera de l'organisme et du site d'une offre.
 *
 * @param organization         fiche reconnue sans hésitation ; absente sinon
 * @param similarOrganizations fiches proches, à comparer avant d'en créer une ; vide si l'organisme est reconnu
 * @param newOrganization      fiche à créer si aucune ne convient ; absente si l'organisme est reconnu ou non cité
 * @param source               source reconnue sans hésitation ; absente sinon
 * @param newSource            source à créer ; absente si le site a déjà une ou plusieurs sources
 */
public record OfferReferencesResponse(
        Match organization, List<Match> similarOrganizations, CitedOrganization newOrganization,
        Match source, NewSource newSource) {

    public record Match(UUID id, String name, String detail) {

        static Match of(Organization organization) {
            return new Match(organization.getId(), organization.getName(), organization.getAcronym());
        }

        static Match of(Source source) {
            return new Match(source.getId(), source.getName(), source.getUrl());
        }
    }

    public record NewSource(String name, String url) {
    }
}
