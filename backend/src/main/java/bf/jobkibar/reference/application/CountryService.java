package bf.jobkibar.reference.application;

import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.infrastructure.CountryRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CountryService {

    private final CountryRepository countries;
    private final AuditTrail audit;

    CountryService(CountryRepository countries, AuditTrail audit) {
        this.countries = countries;
        this.audit = audit;
    }

    public Page<PublicReferenceResponse> listPublic(Pageable pageable) {
        return countries.findByActiveTrue(pageable).map(PublicReferenceResponse::of);
    }

    public Page<CountryResponse> list(Pageable pageable) {
        return countries.findAll(pageable).map(CountryResponse::of);
    }

    public CountryResponse get(UUID id) {
        return CountryResponse.of(find(id));
    }

    @Transactional
    public CountryResponse create(CountryCreateRequest request, UUID actorId) {
        if (countries.existsByCode(request.code())) {
            throw ApiException.conflict("Un pays porte déjà ce code.");
        }
        Country created = countries.saveAndFlush(
                new Country(request.code(), request.nameFr(), request.nameEn(), request.active()));
        audit.created(AuditSubject.COUNTRY, created.getId(), created.getNameFr(), valuesOf(created), actorId);
        return CountryResponse.of(created);
    }

    @Transactional
    public CountryResponse update(UUID id, CountryUpdateRequest request, UUID actorId) {
        Country entity = find(id);
        Map<String, String> before = valuesOf(entity);
        entity.update(request.nameFr(), request.nameEn(), request.active());
        countries.saveAndFlush(entity);
        audit.updated(AuditSubject.COUNTRY, id, entity.getNameFr(), before, valuesOf(entity), actorId);
        return CountryResponse.of(entity);
    }

    /** Valeurs suivies par le journal, par libellé. */
    private static Map<String, String> valuesOf(Country entity) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Code", entity.getCode());
        values.put("Nom français", entity.getNameFr());
        values.put("Nom anglais", entity.getNameEn());
        values.put("Actif", entity.isActive() ? "oui" : "non");
        return values;
    }

    private Country find(UUID id) {
        return countries.findById(id).orElseThrow(() -> ApiException.notFound("Ce pays est introuvable."));
    }
}
