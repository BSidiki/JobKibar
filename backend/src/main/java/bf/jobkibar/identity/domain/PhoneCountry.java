package bf.jobkibar.identity.domain;

import java.util.Arrays;
import java.util.Optional;

/** Pays couverts, reconnus à l'indicatif du téléphone : un candidat n'indique pas son pays. */
public enum PhoneCountry {
    BF("+226"), ML("+223"), NE("+227");

    private final String prefix;

    PhoneCountry(String prefix) {
        this.prefix = prefix;
    }

    public String prefix() {
        return prefix;
    }

    public static Optional<PhoneCountry> of(String phone) {
        return phone == null
                ? Optional.empty()
                : Arrays.stream(values()).filter(country -> phone.startsWith(country.prefix)).findFirst();
    }
}
