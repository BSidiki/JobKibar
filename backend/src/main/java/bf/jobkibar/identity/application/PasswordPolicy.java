package bf.jobkibar.identity.application;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import org.springframework.util.StringUtils;

/** Règles communes à tous les mots de passe. */
final class PasswordPolicy {

    static final int MIN_LENGTH = 12;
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

    static boolean accepts(String password) {
        return StringUtils.hasText(password) && password.length() >= MIN_LENGTH
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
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
