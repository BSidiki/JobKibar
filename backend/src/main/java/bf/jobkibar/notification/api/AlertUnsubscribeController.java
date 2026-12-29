package bf.jobkibar.notification.api;

import bf.jobkibar.notification.application.SavedSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lien d'arrêt des alertes, ouvert depuis un e-mail sans se connecter. L'ouvrir ne coupe rien : les messageries visitent
 * les liens pour les analyser. Le bouton de la page, ou celui de la messagerie (RFC 8058), envoie un POST.
 */
@RestController
@RequestMapping("/api/v1/public/alerts/unsubscribe")
@Tag(name = "Alertes par e-mail")
public class AlertUnsubscribeController {

    private static final MediaType HTML = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);

    private final SavedSearchService service;

    public AlertUnsubscribeController(SavedSearchService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Page de confirmation avant l'arrêt des alertes")
    public ResponseEntity<String> confirm(@RequestParam UUID key, @RequestParam(defaultValue = "fr") String lang) {
        boolean english = isEnglish(lang);
        // Sans attribut action, le formulaire est envoyé à l'adresse de la page, clé comprise.
        return page(english, english ? "Stop alerts?" : "Arrêter les alertes ?", english
                ? "<p>JobKibar will no longer send you new notices by e-mail. Your searches stay saved.</p>"
                        + "<form method=\"post\"><button>Stop all alerts</button></form>"
                : "<p>JobKibar ne vous enverra plus les nouveaux avis par e-mail. Vos recherches restent "
                        + "enregistrées.</p><form method=\"post\"><button>Arrêter toutes les alertes</button></form>");
    }

    /** Une clé inconnue, par exemple celle d'un compte supprimé, reçoit la même réponse. */
    @PostMapping
    @Operation(summary = "Couper toutes les alertes de la personne qui a reçu cette clé")
    public ResponseEntity<String> unsubscribe(
            @RequestParam UUID key, @RequestParam(defaultValue = "fr") String lang) {
        service.unsubscribe(key);
        boolean english = isEnglish(lang);
        return page(english, english ? "Alerts stopped" : "Alertes arrêtées", english
                ? "<p>You can turn them on again in the JobKibar app, under \"My searches\".</p>"
                : "<p>Vous pouvez les réactiver dans l'application JobKibar, sous « Mes recherches ».</p>");
    }

    private static boolean isEnglish(String language) {
        return "en".equals(language);
    }

    private static ResponseEntity<String> page(boolean english, String title, String content) {
        return ResponseEntity.ok().contentType(HTML).body("""
                <!doctype html>
                <html lang="%s">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="robots" content="noindex">
                <title>%s - JobKibar</title>
                <style>
                body { font: 18px/1.5 sans-serif; max-width: 32rem; margin: 3rem auto; padding: 0 1rem; }
                button { font: inherit; padding: .7rem 1.2rem; }
                </style>
                </head>
                <body><h1>%s</h1>%s</body>
                </html>
                """.formatted(english ? "en" : "fr", title, title, content));
    }
}
