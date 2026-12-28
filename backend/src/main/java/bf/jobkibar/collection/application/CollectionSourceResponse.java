package bf.jobkibar.collection.application;

import bf.jobkibar.reference.domain.Source;
import java.util.UUID;

/** Source que le collecteur a le droit de consulter. */
public record CollectionSourceResponse(
        UUID id, String name, String url, String countryCode, String organizationName) {

    static CollectionSourceResponse of(Source source) {
        var country = source.getCountry();
        var organization = source.getOrganization();
        return new CollectionSourceResponse(source.getId(), source.getName(), source.getUrl(),
                country == null ? null : country.getCode(), organization == null ? null : organization.getName());
    }
}
