package bf.jobkibar.recruitment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/**
 * Ce que le collecteur a déposé, conservé même si l'avis est corrigé ensuite : l'offre reste ainsi reconnue.
 *
 * @param reference        distingue plusieurs offres d'une même page ; absent sinon
 * @param organizationName nom de l'organisme tel qu'écrit par la source
 */
@Embeddable
public record CollectedOrigin(
        @Column(name = "collected_at", updatable = false) Instant collectedAt,
        @Column(name = "collected_url", updatable = false) String url,
        @Column(name = "collected_reference", updatable = false) String reference,
        @Column(name = "collected_organization", updatable = false) String organizationName) {
}
