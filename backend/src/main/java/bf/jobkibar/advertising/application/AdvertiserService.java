package bf.jobkibar.advertising.application;

import static bf.jobkibar.common.persistence.CommonSpecifications.containsText;

import bf.jobkibar.advertising.domain.Advertiser;
import bf.jobkibar.advertising.infrastructure.AdvertiserRepository;
import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdvertiserService {

    private static final Set<String> SORTABLE = Set.of("name", "createdAt");

    private final AdvertiserRepository advertisers;
    private final AuditTrail audit;

    AdvertiserService(AdvertiserRepository advertisers, AuditTrail audit) {
        this.advertisers = advertisers;
        this.audit = audit;
    }

    public Page<AdvertiserResponse> search(String text, Pageable pageable) {
        return advertisers.findAll(containsText(text, "name", "contactName"), SortRules.restrict(pageable, SORTABLE))
                .map(AdvertiserResponse::of);
    }

    @Transactional
    public AdvertiserResponse create(AdvertiserRequest request, UUID actorId) {
        requireUnique(request, null);
        Advertiser created = advertisers.saveAndFlush(new Advertiser(
                request.name(), request.contactName(), request.contactPhone(), request.contactEmail()));
        audit.created(AuditSubject.ADVERTISER, created.getId(), created.getName(), valuesOf(created), actorId);
        return AdvertiserResponse.of(created);
    }

    @Transactional
    public AdvertiserResponse update(UUID id, AdvertiserRequest request, UUID actorId) {
        Advertiser advertiser = advertisers.findById(id)
                .orElseThrow(() -> ApiException.notFound("Cet annonceur est introuvable."));
        requireUnique(request, id);
        Map<String, String> before = valuesOf(advertiser);
        advertiser.update(request.name(), request.contactName(), request.contactPhone(), request.contactEmail());
        advertisers.saveAndFlush(advertiser);
        audit.updated(AuditSubject.ADVERTISER, id, advertiser.getName(), before, valuesOf(advertiser), actorId);
        return AdvertiserResponse.of(advertiser);
    }

    private void requireUnique(AdvertiserRequest request, UUID ignoredId) {
        if (advertisers.existsNamed(request.name().strip(), ignoredId)) {
            throw ApiException.conflict("Un annonceur du même nom existe déjà.");
        }
    }

    /** Valeurs suivies par le journal, par libellé. */
    private static Map<String, String> valuesOf(Advertiser advertiser) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Nom", advertiser.getName());
        values.put("Contact", advertiser.getContactName());
        values.put("Téléphone", advertiser.getContactPhone());
        values.put("E-mail", advertiser.getContactEmail());
        return values;
    }
}
