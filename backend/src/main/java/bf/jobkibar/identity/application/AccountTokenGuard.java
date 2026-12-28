package bf.jobkibar.identity.application;

import bf.jobkibar.common.security.AccessTokenGuard;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Relit le compte à chaque requête protégée : désactivation et changement de droits s'appliquent aussitôt. */
@Component
class AccountTokenGuard implements AccessTokenGuard {

    private final AppUserRepository users;

    AccountTokenGuard(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public boolean isCurrent(UUID accountId, int tokenVersion) {
        return users.existsByIdAndEnabledTrueAndTokenVersion(accountId, tokenVersion);
    }
}
