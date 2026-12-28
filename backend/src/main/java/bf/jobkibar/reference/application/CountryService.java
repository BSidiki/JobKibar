package bf.jobkibar.reference.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.reference.domain.Country;
import bf.jobkibar.reference.infrastructure.CountryRepository;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CountryService {

    private final CountryRepository countries;

    CountryService(CountryRepository countries) {
        this.countries = countries;
    }

    public Page<PublicReferenceResponse> listPublic(Pageable pageable) {
        return countries.findByActiveTrue(pageable)
                .map(entity -> new PublicReferenceResponse(entity.getCode(), entity.getNameFr(), entity.getNameEn()));
    }

    public Page<CountryResponse> list(Pageable pageable) {
        return countries.findAll(pageable).map(CountryResponse::of);
    }

    public CountryResponse get(UUID id) {
        return CountryResponse.of(find(id));
    }

    @Transactional
    public CountryResponse create(CountryCreateRequest request) {
        if (countries.existsByCode(request.code())) {
            throw ApiException.conflict("Un pays porte déjà ce code.");
        }
        return CountryResponse.of(countries.saveAndFlush(
                new Country(request.code(), request.nameFr(), request.nameEn(), request.active())));
    }

    @Transactional
    public CountryResponse update(UUID id, CountryUpdateRequest request) {
        Country entity = find(id);
        entity.update(request.nameFr(), request.nameEn(), request.active());
        return CountryResponse.of(countries.saveAndFlush(entity));
    }

    private Country find(UUID id) {
        return countries.findById(id).orElseThrow(() -> ApiException.notFound("Ce pays est introuvable."));
    }
}
