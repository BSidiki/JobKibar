package bf.jobkibar.identity.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.identity.domain.AccountType;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.List;
import org.springframework.util.StringUtils;

/** Règles communes à tous les mots de passe. */
final class PasswordPolicy {

    private static final int ADMIN_MIN_LENGTH = 12;
    /** Plus court que pour un administrateur : saisi sur un téléphone, il ne protège que des favoris. */
    private static final int CANDIDATE_MIN_LENGTH = 8;
    /** BCrypt ne prend en compte que les 72 premiers octets. */
    static final int MAX_BYTES = 72;
    static final Duration TEMPORARY_LIFETIME = Duration.ofDays(7);

    /** Sans 0, O, 1, I ni L, faciles à confondre en recopiant. */
    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final int GROUPS = 4;
    private static final int GROUP_LENGTH = 4;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordPolicy() {
    }

    static int minLength(AccountType type) {
        return type == AccountType.ADMIN ? ADMIN_MIN_LENGTH : CANDIDATE_MIN_LENGTH;
    }

    static boolean accepts(AccountType type, String password) {
        return StringUtils.hasText(password) && password.length() >= minLength(type)
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }

    /** Refuse un mot de passe inacceptable, en nommant le champ de la requête qui le porte. */
    static void require(AccountType type, String field, String password) {
        if (!accepts(type, password)) {
            throw ApiException.invalid(List.of(new FieldViolation(field, "PasswordPolicy", "Choisissez entre "
                    + minLength(type) + " et " + MAX_BYTES + " caractères ; une lettre accentuée compte double.")));
        }
    }

    /** Mot de passe aléatoire d'environ 79 bits, par exemple {@code k7mp-x2hd-9wqa-tr4e}. */
    static String generateTemporary() {
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < GROUPS * GROUP_LENGTH; i++) {
            if (i > 0 && i % GROUP_LENGTH == 0) {
                password.append('-');
            }
            password.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return password.toString();
    }
}
