package bf.jobkibar.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    void countsCharactersThenBytes() {
        assertThat(PasswordPolicy.accepts("a".repeat(11))).isFalse();
        assertThat(PasswordPolicy.accepts("a".repeat(12))).isTrue();
        assertThat(PasswordPolicy.accepts("é".repeat(36))).isTrue();
        assertThat(PasswordPolicy.accepts("é".repeat(37))).isFalse();
        assertThat(PasswordPolicy.accepts(" ".repeat(12))).isFalse();
        assertThat(PasswordPolicy.accepts(null)).isFalse();
    }

    @Test
    void generatesAcceptableDistinctPasswords() {
        String password = PasswordPolicy.generateTemporary();
        assertThat(PasswordPolicy.accepts(password)).isTrue();
        assertThat(password).isNotEqualTo(PasswordPolicy.generateTemporary());
    }
}
