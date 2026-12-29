package bf.jobkibar.recruitment.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * Niveaux d'études proposés par l'application. Le niveau d'un avis reste le texte de la source : chaque niveau est
 * reconnu sous ses écritures courantes, par une expression appliquée au texte sans majuscule ni accent.
 */
public enum EducationLevel {
    CEP("\\mcepe?\\M"),
    BEPC("\\mbepc\\M"),
    CAP_BEP("\\m(cap|bep|cqp|bqp)\\M"),
    /** « Bac », mais ni « Bac+3 », ni « Bac + 3 ». */
    BAC("\\m(bac|baccalaureat)\\M(?!\\s*\\+)"),
    BAC2("\\m(bts|dut|deug|dts)\\M|\\mbac\\s*\\+\\s*2"),
    LICENCE("\\m(licence|bachelor|bachelors)\\M|\\mbac\\s*\\+\\s*3"),
    MASTER("\\m(master|masters|maitrise|dess|dea|msc|mba|ingenieur)\\M|\\mbac\\s*\\+\\s*[45]"),
    DOCTORAT("\\m(doctorat|phd|doctorate)\\M|\\mbac\\s*\\+\\s*[78]");

    private final String pattern;

    EducationLevel(String pattern) {
        this.pattern = pattern;
    }

    /** Expression régulière de PostgreSQL. */
    public String pattern() {
        return pattern;
    }

    public static Optional<EducationLevel> fromCode(String code) {
        return Arrays.stream(values()).filter(level -> level.name().equals(code)).findFirst();
    }
}
