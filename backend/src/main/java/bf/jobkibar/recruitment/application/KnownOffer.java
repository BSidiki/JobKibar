package bf.jobkibar.recruitment.application;

import java.util.UUID;

/**
 * Avis déjà enregistré pour une offre.
 *
 * @param lacksOrganization brouillon sans organisme ; faux à tout autre statut
 * @param lacksSource       brouillon sans source ; faux à tout autre statut
 */
public record KnownOffer(UUID id, String title, boolean lacksOrganization, boolean lacksSource) {
}
