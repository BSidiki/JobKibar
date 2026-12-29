package bf.jobkibar.reporting.application;

import bf.jobkibar.reference.domain.OrganizationSector;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Usage réel des référentiels. Un élément jamais utilisé est présent, avec zéro. */
public record ReferenceUsageResponse(
        List<SourceUsage> sources, List<CategoryUsage> categories, List<SectorUsage> sectors) {

    /** @param lastCollectedAt absent si la collecte n'a jamais rien déposé depuis cette source */
    public record SourceUsage(UUID sourceId, long notices, long collected, Instant lastCollectedAt) {
    }

    public record CategoryUsage(UUID categoryId, long notices, long published) {
    }

    /** @param organizations organismes actifs */
    public record SectorUsage(OrganizationSector sector, long organizations, long published) {
    }
}
