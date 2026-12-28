package bf.jobkibar.identity.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties("jobkibar.security.bootstrap-admin")
public record BootstrapAdminProperties(String email, String password, String fullName) {

    boolean isConfigured() {
        return StringUtils.hasText(email) || StringUtils.hasText(password);
    }

    /** Masque le mot de passe : un record affiche sinon tous ses champs. */
    @Override
    public String toString() {
        return "BootstrapAdminProperties[configured=" + isConfigured() + "]";
    }
}
