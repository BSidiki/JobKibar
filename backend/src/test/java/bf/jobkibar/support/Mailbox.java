package bf.jobkibar.support;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.client.RestClient;

/** Lit les e-mails réellement remis au serveur SMTP de test. */
public class Mailbox {

    private static final Pattern CODE = Pattern.compile("^(\\d{6})$", Pattern.MULTILINE);

    private final RestClient client = RestClient.create();
    private final String url;

    Mailbox(String url) {
        this.url = url;
    }

    /** Textes des messages reçus par cette adresse, du plus récent au plus ancien. */
    public List<String> textsFor(String email) {
        return idsFor(email).stream().<String>map(id -> JsonPath.read(get("/api/v1/message/" + id), "$.Text"))
                .map(text -> text.replace("\r\n", "\n")).toList();
    }

    /** Valeur de cet en-tête dans le message le plus récent reçu par cette adresse. */
    public String lastHeaderFor(String email, String name) {
        return JsonPath.read(get("/api/v1/message/" + idsFor(email).getFirst() + "/headers"), "$['" + name + "'][0]");
    }

    public String lastCodeFor(String email) {
        Matcher matcher = CODE.matcher(textsFor(email).getFirst());
        if (!matcher.find()) {
            throw new AssertionError("Aucun code dans le dernier e-mail");
        }
        return matcher.group(1);
    }

    private List<String> idsFor(String email) {
        String found = get("/api/v1/search?query=" + URLEncoder.encode("to:\"" + email + "\"", StandardCharsets.UTF_8));
        return JsonPath.read(found, "$.messages[*].ID");
    }

    private String get(String path) {
        return client.get().uri(URI.create(url + path)).retrieve().body(String.class);
    }
}
