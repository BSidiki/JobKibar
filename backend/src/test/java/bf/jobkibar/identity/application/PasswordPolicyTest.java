package bf.jobkibar.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import bf.jobkibar.identity.domain.AccountType;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    void countsCharactersThenBytes() {
        assertThat(PasswordPolicy.accepts(AccountType.ADMIN, "a".repeat(11))).isFalse();
        assertThat(PasswordPolicy.accepts(AccountType.ADMIN, "a".repeat(12))).isTrue();
        assertThat(PasswordPolicy.accepts(AccountType.ADMIN, "é".repeat(36))).isTrue();
        assertThat(PasswordPolicy.accepts(AccountType.ADMIN, "é".repeat(37))).isFalse();
        assertThat(PasswordPolicy.accepts(AccountType.ADMIN, " ".repeat(12))).isFalse();
        assertThat(PasswordPolicy.accepts(AccountType.ADMIN, null)).isFalse();
    }

    @Test
    void acceptsShorterPasswordsForCandidates() {
        assertThat(PasswordPolicy.accepts(AccountType.CANDIDATE, "a".repeat(7))).isFalse();
        assertThat(PasswordPolicy.accepts(AccountType.CANDIDATE, "a".repeat(8))).isTrue();
        assertThat(PasswordPolicy.accepts(AccountType.CANDIDATE, "é".repeat(37))).isFalse();
    }

    @Test
    void generatesAcceptableDistinctPasswords() {
        String password = PasswordPolicy.generateTemporary();
        assertThat(PasswordPolicy.accepts(AccountType.ADMIN, password)).isTrue();
        assertThat(password).isNotEqualTo(PasswordPolicy.generateTemporary());
    }
}
