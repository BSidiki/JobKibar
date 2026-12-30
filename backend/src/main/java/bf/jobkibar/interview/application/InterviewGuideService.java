package bf.jobkibar.interview.application;

import bf.jobkibar.subscription.application.PremiumAccess;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Fiches lues une fois au démarrage. La fiche générale est ouverte à tous les candidats, les autres aux abonnés Premium. */
@Service
public class InterviewGuideService {

    private final List<InterviewGuide> french;
    private final List<InterviewGuide> english;
    private final PremiumAccess premium;

    InterviewGuideService(JsonMapper json, PremiumAccess premium) throws IOException {
        this.french = read(json, "fr");
        this.english = read(json, "en");
        this.premium = premium;
    }

    /** La fiche générale d'abord, puis une par catégorie. */
    public List<InterviewGuideResponse> list(UUID userId, String language) {
        boolean subscriber = premium.isPremium(userId);
        return ("en".equals(language) ? english : french).stream()
                .map(guide -> InterviewGuideResponse.of(guide,
                        !subscriber && !InterviewGuide.GENERAL.equals(guide.code())))
                .toList();
    }

    private static List<InterviewGuide> read(JsonMapper json, String language) throws IOException {
        try (InputStream file = new ClassPathResource("interview/guides_" + language + ".json").getInputStream()) {
            return json.readValue(file, new TypeReference<List<InterviewGuide>>() { });
        }
    }
}
