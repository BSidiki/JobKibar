package bf.jobkibar.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.identity.infrastructure.AppRoleRepository;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Cas où aucun compte ne doit être créé. La création réelle est couverte par AuthenticationIT. */
@ExtendWith(MockitoExtension.class)
class SuperAdminBootstrapTest {

    @Mock
    private AppUserRepository users;
    @Mock
    private AppRoleRepository roles;
    @Mock
    private PasswordEncoder passwordEncoder;

    @AfterEach
    void neverCreatesAccount() {
        verify(users, never()).save(any());
    }

    @Test
    @DisplayName("Sans effet lorsqu'un SUPER_ADMIN existe déjà")
    void doesNothingWhenSuperAdminExists() {
        when(users.existsByRolesCode(Roles.SUPER_ADMIN)).thenReturn(true);
        assertThatCode(() -> run("autre@exemple.test", "un-mot-de-passe-solide")).doesNotThrowAnyException();
    }

    @Test
    void doesNothingWhenNotConfigured() {
        assertThatCode(() -> run("", "")).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource({
            "'', un-mot-de-passe-solide, EMAIL",
            "pas-un-email, un-mot-de-passe-solide, EMAIL",
            "admin@exemple.test, '', PASSWORD",
            "admin@exemple.test, A_REMPLACER, PASSWORD",
    })
    void refusesWeakOrIncompleteConfiguration(String email, String password, String faultyVariable) {
        assertThatIllegalStateException().isThrownBy(() -> run(email, password))
                .withMessageContaining("JOBKIBAR_BOOTSTRAP_ADMIN_" + faultyVariable);
    }

    @Test
    void refusesPasswordTruncatedByBcrypt() {
        assertThatIllegalStateException().isThrownBy(() -> run("admin@exemple.test", "é".repeat(37)));
    }

    @Test
    void neverPrintsPassword() {
        assertThat(new BootstrapAdminProperties("a@b.c", "secret-a-masquer", null).toString())
                .doesNotContain("secret-a-masquer");
    }

    private void run(String email, String password) {
        new SuperAdminBootstrap(new BootstrapAdminProperties(email, password, null), users, roles, passwordEncoder)
                .run(null);
    }
}
