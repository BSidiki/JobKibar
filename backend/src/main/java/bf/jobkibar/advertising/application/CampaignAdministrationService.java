package bf.jobkibar.advertising.application;

import static bf.jobkibar.advertising.infrastructure.CampaignSpecifications.isInState;
import static bf.jobkibar.common.persistence.CommonSpecifications.containsText;
import static bf.jobkibar.common.persistence.CommonSpecifications.hasReference;

import bf.jobkibar.advertising.domain.Advertiser;
import bf.jobkibar.advertising.domain.Campaign;
import bf.jobkibar.advertising.domain.CampaignContent;
import bf.jobkibar.advertising.domain.CampaignImage;
import bf.jobkibar.advertising.domain.CampaignState;
import bf.jobkibar.advertising.domain.CampaignStatus;
import bf.jobkibar.advertising.domain.Placement;
import bf.jobkibar.advertising.infrastructure.AdvertiserRepository;
import bf.jobkibar.advertising.infrastructure.CampaignCounters;
import bf.jobkibar.advertising.infrastructure.CampaignCounters.Totals;
import bf.jobkibar.advertising.infrastructure.CampaignRepository;
import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.common.storage.ObjectStorage;
import bf.jobkibar.reference.application.ReferenceLookup;
import bf.jobkibar.reference.domain.Country;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Préparation et diffusion des campagnes. Une campagne ne se supprime pas : ses chiffres restent consultables. */
@Service
@Transactional(readOnly = true)
public class CampaignAdministrationService {

    static final int MAX_DAYS = 366;

    private static final Set<String> SORTABLE = Set.of("name", "startDate", "endDate", "createdAt");

    private final CampaignRepository campaigns;
    private final AdvertiserRepository advertisers;
    private final CampaignCounters counters;
    private final ReferenceLookup references;
    private final ObjectStorage storage;
    private final AuditTrail audit;
    private final Clock clock;

    CampaignAdministrationService(CampaignRepository campaigns, AdvertiserRepository advertisers,
            CampaignCounters counters, ReferenceLookup references, ObjectStorage storage, AuditTrail audit,
            Clock clock) {
        this.campaigns = campaigns;
        this.advertisers = advertisers;
        this.counters = counters;
        this.references = references;
        this.storage = storage;
        this.audit = audit;
        this.clock = clock;
    }

    public Page<CampaignResponse> search(String text, UUID advertiserId, CampaignState state, Pageable pageable) {
        LocalDate today = LocalDate.now(clock);
        Specification<Campaign> filter = Specification.allOf(
                containsText(text, "name"), hasReference("advertiser", advertiserId), isInState(state, today));
        Page<Campaign> page = campaigns.findAll(filter, SortRules.restrict(pageable, SORTABLE));
        Map<UUID, Totals> totals = counters.totals(page.map(Campaign::getId).getContent());
        return page.map(campaign -> CampaignResponse.of(
                campaign, totals.getOrDefault(campaign.getId(), Totals.NONE), today));
    }

    public CampaignResponse get(UUID id) {
        return toResponse(find(id));
    }

    public List<CampaignDayResponse> days(UUID id) {
        find(id);
        return counters.days(id).stream()
                .map(day -> new CampaignDayResponse(day.day(), day.views(), day.clicks())).toList();
    }

    @Transactional
    public CampaignResponse create(CampaignRequest request, UUID actorId) {
        Campaign created = campaigns.saveAndFlush(new Campaign(toContent(request, Set.of())));
        audit.created(AuditSubject.CAMPAIGN, created.getId(), created.getName(), valuesOf(created), actorId);
        return toResponse(created);
    }

    /** Possible aussi pendant la diffusion, par exemple pour prolonger une campagne. */
    @Transactional
    public CampaignResponse update(UUID id, CampaignRequest request, UUID actorId) {
        if (request.version() == null) {
            throw ApiException.invalid(List.of(new FieldViolation("version", "NotNull", "ne doit pas être nul")));
        }
        Campaign campaign = find(id, request.version());
        CampaignContent content = toContent(request, campaign.getCountries());
        Map<String, String> before = valuesOf(campaign);
        campaign.update(content);
        campaigns.saveAndFlush(campaign);
        audit.updated(AuditSubject.CAMPAIGN, id, campaign.getName(), before, valuesOf(campaign), actorId);
        return toResponse(campaign);
    }

    @Transactional
    public CampaignResponse setActive(UUID id, CampaignActivationRequest request, UUID actorId) {
        Campaign campaign = find(id, request.version());
        boolean active = request.active();
        if (active == (campaign.getStatus() == CampaignStatus.ACTIVE)
                || (!active && campaign.getStatus() == CampaignStatus.BROUILLON)) {
            throw ApiException.conflict(active
                    ? "Cette campagne est déjà en diffusion." : "Cette campagne n'est pas en diffusion.");
        }
        if (active && campaign.getEndDate().isBefore(LocalDate.now(clock))) {
            throw ApiException.conflict(
                    "La dernière date de cette campagne est passée. Modifiez d'abord sa période.");
        }
        campaign.setActive(active);
        campaigns.saveAndFlush(campaign);
        audit.record(AuditSubject.CAMPAIGN, id, campaign.getName(),
                active ? "START_CAMPAIGN" : "STOP_CAMPAIGN", null, actorId);
        return toResponse(campaign);
    }

    /** Le fichier part en dernier : si le stockage échoue, la campagne garde son image précédente. */
    @Transactional
    public CampaignResponse setImage(UUID id, long version, byte[] content, UUID actorId) {
        BannerFile file = BannerFile.read(content);
        Campaign campaign = find(id, version);
        UUID imageId = UUID.randomUUID();
        CampaignImage image = new CampaignImage(imageId, "campaigns/" + id + "/" + imageId + "." + file.extension(),
                file.contentType(), content.length, file.width(), file.height());
        campaign.setImage(image);
        campaigns.saveAndFlush(campaign);
        audit.record(AuditSubject.CAMPAIGN, id, campaign.getName(), "SET_IMAGE",
                file.width() + " × " + file.height() + " pixels", actorId);
        storage.put(image.key(), image.contentType(), content);
        return toResponse(campaign);
    }

    /** L'image n'est plus servie, mais son fichier reste dans le stockage. */
    @Transactional
    public CampaignResponse removeImage(UUID id, long version, UUID actorId) {
        Campaign campaign = find(id, version);
        if (campaign.getImage() == null) {
            throw ApiException.notFound("Cette campagne n'a pas d'image.");
        }
        campaign.setImage(null);
        campaigns.saveAndFlush(campaign);
        audit.record(AuditSubject.CAMPAIGN, id, campaign.getName(), "REMOVE_IMAGE", null, actorId);
        return toResponse(campaign);
    }

    /** N'ouvre pas de transaction : joindre le stockage ne doit pas retenir une connexion à la base. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public ImageContent openImage(UUID id) {
        CampaignImage image = find(id).getImage();
        if (image == null) {
            throw ApiException.notFound("Cette campagne n'a pas d'image.");
        }
        return new ImageContent(image.contentType(), image.size(), storage.open(image.key()));
    }

    private Campaign find(UUID id) {
        return campaigns.findById(id).orElseThrow(() -> ApiException.notFound("Cette campagne est introuvable."));
    }

    private Campaign find(UUID id, long version) {
        Campaign campaign = find(id);
        if (campaign.getVersion() != version) {
            throw new ObjectOptimisticLockingFailureException(Campaign.class, id);
        }
        return campaign;
    }

    /** Un pays désactivé reste accepté s'il était déjà choisi. */
    private CampaignContent toContent(CampaignRequest request, Set<Country> current) {
        List<FieldViolation> violations = new ArrayList<>();
        if (request.endDate().isBefore(request.startDate())) {
            violations.add(new FieldViolation("endDate", "EndBeforeStart", "Le dernier jour précède le premier."));
        } else if (!request.endDate().isBefore(request.startDate().plusDays(MAX_DAYS))) {
            violations.add(new FieldViolation("endDate", "TooLong", "Une campagne dure un an au plus."));
        }
        if (StringUtils.hasText(request.titleEn()) != StringUtils.hasText(request.textEn())) {
            String missing = StringUtils.hasText(request.titleEn()) ? "textEn" : "titleEn";
            violations.add(new FieldViolation(missing, "EnglishIncomplete",
                    "Renseignez le titre et le texte anglais, ou aucun des deux."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        Advertiser advertiser = advertisers.findById(request.advertiserId())
                .orElseThrow(() -> ApiException.unknownReference("advertiserId", "Cet annonceur n'existe pas."));
        Map<String, Country> known = current.stream().collect(Collectors.toMap(Country::getCode, country -> country));
        Set<Country> countries = request.countries().stream()
                .map(code -> known.containsKey(code) ? known.get(code) : countryNamed(code))
                .collect(Collectors.toSet());
        return new CampaignContent(advertiser, request.name(), request.placement(), countries, request.startDate(),
                request.endDate(), request.titleFr(), request.textFr(), request.titleEn(), request.textEn(),
                request.targetUrl(), request.price());
    }

    private Country countryNamed(String code) {
        try {
            return references.countryByCode(code);
        } catch (ApiException ex) {
            throw ApiException.unknownReference("countries", "Un de ces pays n'existe pas ou est désactivé.");
        }
    }

    private CampaignResponse toResponse(Campaign campaign) {
        Totals totals = counters.totals(List.of(campaign.getId())).getOrDefault(campaign.getId(), Totals.NONE);
        return CampaignResponse.of(campaign, totals, LocalDate.now(clock));
    }

    /** Valeurs suivies par le journal, par libellé. */
    private static Map<String, String> valuesOf(Campaign campaign) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Nom", campaign.getName());
        values.put("Annonceur", campaign.getAdvertiser().getName());
        values.put("Emplacement", campaign.getPlacement() == Placement.LISTE ? "liste des avis" : "fiche d'un avis");
        values.put("Pays", campaign.getCountries().stream().map(Country::getNameFr).sorted()
                .collect(Collectors.joining(", ")));
        values.put("Premier jour", campaign.getStartDate().toString());
        values.put("Dernier jour", campaign.getEndDate().toString());
        values.put("Titre français", campaign.getTitleFr());
        values.put("Texte français", campaign.getTextFr());
        values.put("Titre anglais", campaign.getTitleEn());
        values.put("Texte anglais", campaign.getTextEn());
        values.put("Lien", campaign.getTargetUrl());
        values.put("Montant (FCFA)",
                campaign.getPrice() == null ? null : campaign.getPrice().toBigInteger().toString());
        return values;
    }
}
