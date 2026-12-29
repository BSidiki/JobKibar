package bf.jobkibar.advertising.application;

import static bf.jobkibar.common.persistence.CommonSpecifications.containsText;

import bf.jobkibar.advertising.domain.Advertiser;
import bf.jobkibar.advertising.infrastructure.AdvertiserRepository;
import bf.jobkibar.advertising.infrastructure.CampaignCounters;
import bf.jobkibar.advertising.infrastructure.CampaignCounters.CampaignCount;
import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.reference.application.ReferenceLookup;
import bf.jobkibar.reference.domain.Country;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class AdvertiserService {

    private static final Set<String> SORTABLE = Set.of("name", "createdAt");

    private final AdvertiserRepository advertisers;
    private final CampaignCounters counters;
    private final ReferenceLookup references;
    private final AuditTrail audit;
    private final Clock clock;

    AdvertiserService(AdvertiserRepository advertisers, CampaignCounters counters, ReferenceLookup references,
            AuditTrail audit, Clock clock) {
        this.advertisers = advertisers;
        this.counters = counters;
        this.references = references;
        this.audit = audit;
        this.clock = clock;
    }

    public Page<AdvertiserResponse> search(String text, Pageable pageable) {
        Page<Advertiser> page = advertisers.findAll(
                containsText(text, "name", "contactName"), SortRules.restrict(pageable, SORTABLE));
        Map<UUID, CampaignCount> counts = countsOf(page.map(Advertiser::getId).getContent());
        return page.map(advertiser -> toResponse(advertiser, counts));
    }

    @Transactional
    public AdvertiserResponse create(AdvertiserRequest request, UUID actorId) {
        requireUnique(request, null);
        Advertiser created = advertisers.saveAndFlush(new Advertiser(
                request.name(), request.contactName(), request.contactPhone(), request.contactEmail(),
                request.kind(), countryOf(request, null)));
        audit.created(AuditSubject.ADVERTISER, created.getId(), created.getName(), valuesOf(created), actorId);
        return toResponse(created, Map.of());
    }

    @Transactional
    public AdvertiserResponse update(UUID id, AdvertiserRequest request, UUID actorId) {
        Advertiser advertiser = advertisers.findById(id)
                .orElseThrow(() -> ApiException.notFound("Cet annonceur est introuvable."));
        requireUnique(request, id);
        Map<String, String> before = valuesOf(advertiser);
        advertiser.update(request.name(), request.contactName(), request.contactPhone(), request.contactEmail(),
                request.kind(), countryOf(request, advertiser.getCountry()));
        advertisers.saveAndFlush(advertiser);
        audit.updated(AuditSubject.ADVERTISER, id, advertiser.getName(), before, valuesOf(advertiser), actorId);
        return toResponse(advertiser, countsOf(List.of(id)));
    }

    private Map<UUID, CampaignCount> countsOf(List<UUID> ids) {
        return counters.campaigns(ids, LocalDate.now(clock));
    }

    private static AdvertiserResponse toResponse(Advertiser advertiser, Map<UUID, CampaignCount> counts) {
        CampaignCount count = counts.getOrDefault(advertiser.getId(), CampaignCount.NONE);
        return AdvertiserResponse.of(advertiser, count.total(), count.running());
    }

    /** Un pays désactivé depuis reste accepté là où il était déjà choisi. */
    private Country countryOf(AdvertiserRequest request, Country current) {
        String code = request.countryCode();
        if (!StringUtils.hasText(code)) {
            return null;
        }
        return current != null && current.getCode().equals(code) ? current : references.countryByCode(code);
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
        values.put("Type", advertiser.getKind() == null ? null : advertiser.getKind().name());
        values.put("Pays", advertiser.getCountry() == null ? null : advertiser.getCountry().getNameFr());
        return values;
    }
}
