package bf.jobkibar.identity.application;

import bf.jobkibar.common.security.Roles;
import bf.jobkibar.identity.domain.AppRole;
import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.infrastructure.AppRoleRepository;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Crée le premier SUPER_ADMIN à partir de variables d'environnement. Sans effet dès qu'un SUPER_ADMIN
 * existe : ces variables ne permettent ni de réinitialiser un mot de passe, ni d'ajouter un second compte.
 */
@Component
public class SuperAdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrap.class);
    private static final int MIN_PASSWORD_LENGTH = 12;
    /** BCrypt ne prend en compte que les 72 premiers octets. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final BootstrapAdminProperties properties;
    private final AppUserRepository users;
    private final AppRoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    SuperAdminBootstrap(BootstrapAdminProperties properties, AppUserRepository users, AppRoleRepository roles,
            PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRolesCode(Roles.SUPER_ADMIN)) {
            return;
        }
        if (!properties.isConfigured()) {
            log.warn("Aucun SUPER_ADMIN n'existe. Définir JOBKIBAR_BOOTSTRAP_ADMIN_EMAIL et "
                    + "JOBKIBAR_BOOTSTRAP_ADMIN_PASSWORD puis redémarrer pour le créer.");
            return;
        }
        validate();
        AppRole superAdmin = roles.findByCode(Roles.SUPER_ADMIN)
                .orElseThrow(() -> new IllegalStateException("Rôle SUPER_ADMIN absent de la base."));
        String fullName = StringUtils.hasText(properties.fullName()) ? properties.fullName() : "Super administrateur";
        users.save(new AppUser(properties.email(), passwordEncoder.encode(properties.password()), fullName,
                Set.of(superAdmin)));
        log.info("Premier SUPER_ADMIN créé. Retirer maintenant JOBKIBAR_BOOTSTRAP_ADMIN_PASSWORD de la configuration.");
    }

    private void validate() {
        String email = properties.email();
        if (!StringUtils.hasText(email) || !email.strip().matches("[^@\\s]+@[^@\\s]+")) {
            throw new IllegalStateException("JOBKIBAR_BOOTSTRAP_ADMIN_EMAIL n'est pas une adresse e-mail valide.");
        }
        String password = properties.password();
        if (!StringUtils.hasText(password) || password.length() < MIN_PASSWORD_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new IllegalStateException("JOBKIBAR_BOOTSTRAP_ADMIN_PASSWORD doit contenir entre "
                    + MIN_PASSWORD_LENGTH + " et " + MAX_PASSWORD_BYTES + " caractères.");
        }
    }
}
