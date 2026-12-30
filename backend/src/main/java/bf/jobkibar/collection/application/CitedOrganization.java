package bf.jobkibar.collection.application;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Organisme cité par une liste, séparé de la précision entre parenthèses : « ALIMA (ONG médicale) » donne « ALIMA »,
 * et « Banque islamique de développement (BID) » donne aussi le sigle.
 *
 * @param acronym absent si la parenthèse n'en est pas un
 */
public record CitedOrganization(String name, String acronym) {

    private static final Pattern PRECISION = Pattern.compile("(.*\\S)\\s*\\(([^()]*)\\)");
    private static final Pattern ACRONYM = Pattern.compile("(?=.*\\p{Lu}.*\\p{Lu})[\\p{L}\\d&.-]{2,15}");
    /** Nature d'un organisme, pas son sigle. */
    private static final Set<String> KINDS = Set.of("ONG", "NGO", "SA", "SARL", "SAS", "SASU", "GIE", "EPE", "EPA");

    static CitedOrganization of(String text) {
        Matcher matcher = PRECISION.matcher(text.strip());
        if (!matcher.matches()) {
            return new CitedOrganization(text.strip(), null);
        }
        String precision = matcher.group(2).strip();
        boolean acronym = ACRONYM.matcher(precision).matches() && !KINDS.contains(precision);
        return new CitedOrganization(matcher.group(1), acronym ? precision : null);
    }
}
