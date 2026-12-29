package bf.jobkibar.identity.application;

import bf.jobkibar.identity.domain.AccountType;
import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Noms et adresses des comptes, pour les autres modules. */
@Service
@Transactional(readOnly = true)
public class UserDirectory {

    private final AppUserRepository users;

    UserDirectory(AppUserRepository users) {
        this.users = users;
    }

    public Map<UUID, String> fullNames(Collection<UUID> ids) {
        return users.findAllById(ids).stream().collect(Collectors.toMap(AppUser::getId, AppUser::getFullName));
    }

    /** Adresse à laquelle écrire à ce candidat ; vide si elle n'est pas vérifiée ou si le compte est désactivé. */
    public Optional<String> verifiedCandidateEmail(UUID id) {
        return users.findById(id)
                .filter(user -> user.getType() == AccountType.CANDIDATE && user.isEnabled() && user.isEmailVerified())
                .map(AppUser::getEmail);
    }

    /** Date de création du compte de ce candidat ; vide si son adresse est vérifiée. */
    public Optional<Instant> unverifiedCandidateSince(UUID id) {
        return users.findById(id)
                .filter(user -> user.getType() == AccountType.CANDIDATE && !user.isEmailVerified())
                .map(AppUser::getCreatedAt);
    }
}
