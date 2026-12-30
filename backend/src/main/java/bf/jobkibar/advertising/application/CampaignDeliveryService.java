package bf.jobkibar.advertising.application;

import bf.jobkibar.advertising.domain.Campaign;
import bf.jobkibar.advertising.domain.CampaignImage;
import bf.jobkibar.advertising.domain.Placement;
import bf.jobkibar.advertising.infrastructure.CampaignCounters;
import bf.jobkibar.advertising.infrastructure.CampaignRepository;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.storage.ObjectStorage;
import bf.jobkibar.settings.application.PlatformSettingsService;
import bf.jobkibar.subscription.application.PremiumAccess;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Choix des publicités montrées aux visiteurs, et comptage. Seules les campagnes en cours existent ici. */
@Service
public class CampaignDeliveryService {

    static final int MAX_SELECTED = 5;

    private final CampaignRepository campaigns;
    private final CampaignCounters counters;
    private final PremiumAccess premium;
    private final ObjectStorage storage;
    private final PlatformSettingsService settings;
    private final Clock clock;

    CampaignDeliveryService(CampaignRepository campaigns, CampaignCounters counters, PremiumAccess premium,
            ObjectStorage storage, PlatformSettingsService settings, Clock clock) {
        this.campaigns = campaigns;
        this.counters = counters;
        this.premium = premium;
        this.storage = storage;
        this.settings = settings;
        this.clock = clock;
    }

    /**
     * Tire au sort l'ordre des campagnes, pour partager l'affichage entre les annonceurs.
     *
     * @param countries codes des pays consultés ; vide ou absent : tous
     */
    @Transactional(readOnly = true)
    public CampaignSelection select(Placement placement, Set<String> countries) {
        if (!settings.current().isAdvertisingEnabled()) {
            return CampaignSelection.NONE;
        }
        LocalDate today = LocalDate.now(clock);
        List<Campaign> running = new ArrayList<>(countries == null || countries.isEmpty()
                ? campaigns.findRunning(placement, today)
                : campaigns.findRunning(placement, countries, today));
        Collections.shuffle(running);
        return new CampaignSelection(running.stream().limit(MAX_SELECTED).map(PublicCampaign::of).toList(),
                true);
    }

    /** Aucune publicité pour un abonné Premium : le serveur en décide, pas l'application. */
    @Transactional(readOnly = true)
    public CampaignSelection selectFor(UUID candidateId, Placement placement, Set<String> countries) {
        return premium.isPremium(candidateId) ? CampaignSelection.NONE : select(placement, countries);
    }

    @Transactional
    public void countView(UUID id) {
        count(id, 1, 0);
    }

    @Transactional
    public void countClick(UUID id) {
        count(id, 0, 1);
    }

    /** Sans transaction : une lecture lente ne doit pas retenir une connexion à la base. */
    public ImageContent openImage(UUID id, UUID imageId) {
        CampaignImage image = campaigns.findRunning(id, LocalDate.now(clock)).map(Campaign::getImage)
                .filter(current -> current.id().equals(imageId))
                .orElseThrow(() -> ApiException.notFound("Cette image est introuvable."));
        return new ImageContent(image.contentType(), image.size(), storage.open(image.key()));
    }

    private void count(UUID id, int views, int clicks) {
        if (!counters.add(id, LocalDate.now(clock), views, clicks)) {
            throw ApiException.notFound("Cette campagne n'est pas en cours.");
        }
    }
}
