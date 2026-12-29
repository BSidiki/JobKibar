package bf.jobkibar.identity.application;

import static bf.jobkibar.identity.infrastructure.UserSpecifications.hasRole;
import static bf.jobkibar.identity.infrastructure.UserSpecifications.hasType;
import static bf.jobkibar.identity.infrastructure.UserSpecifications.isEnabled;
import static bf.jobkibar.identity.infrastructure.UserSpecifications.matches;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.security.Roles;
import bf.jobkibar.identity.domain.AccountType;
import bf.jobkibar.identity.domain.AppRole;
import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.domain.UserAction;
import bf.jobkibar.identity.domain.UserEvent;
import bf.jobkibar.identity.infrastructure.AppRoleRepository;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import bf.jobkibar.identity.infrastructure.RefreshTokenRepository;
import bf.jobkibar.identity.infrastructure.UserEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestion des comptes administrateurs par un SUPER_ADMIN ; un compte candidat y est introuvable. Personne ne peut se retirer ses propres droits, et il reste toujours au
 * moins un SUPER_ADMIN actif.
 */
@Service
@Transactional(readOnly = true)
public class UserAdministrationService {

    private static final Set<String> SORTABLE = Set.of("fullName", "email", "lastLoginAt", "createdAt");
    private static final Set<String> HISTORY_SORTABLE = Set.of("createdAt");

    private final AppUserRepository users;
    private final AppRoleRepository roles;
    private final RefreshTokenRepository refreshTokens;
    private final UserEventRepository events;
    private final UserDirectory directory;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    UserAdministrationService(AppUserRepository users, AppRoleRepository roles, RefreshTokenRepository refreshTokens,
            UserEventRepository events, UserDirectory directory, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.roles = roles;
        this.refreshTokens = refreshTokens;
        this.events = events;
        this.directory = directory;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public Page<UserResponse> search(String text, String role, Boolean active, Pageable pageable) {
        Specification<AppUser> filter = Specification.allOf(
                hasType(AccountType.ADMIN), matches(text), hasRole(role), isEnabled(active));
        return users.findAll(filter, SortRules.restrict(pageable, SORTABLE)).map(UserResponse::of);
    }

    public UserResponse get(UUID id) {
        return UserResponse.of(users.findById(id).filter(UserAdministrationService::isAdmin)
                .orElseThrow(UserAdministrationService::notFound));
    }

    public Page<UserEventResponse> history(UUID id, Pageable pageable) {
        if (!users.existsByTypeAndId(AccountType.ADMIN, id)) {
            throw notFound();
        }
        Page<UserEvent> page = events.findByUserId(id, SortRules.restrict(pageable, HISTORY_SORTABLE));
        Map<UUID, String> names = directory.fullNames(page.map(UserEvent::getActorId).toSet());
        return page.map(event -> UserEventResponse.of(event, names.get(event.getActorId())));
    }

    @Transactional
    public TemporaryPasswordResponse create(UserRequest request, UUID actorId) {
        Set<AppRole> assigned = findRoles(request.roles());
        if (users.existsByTypeAndEmail(AccountType.ADMIN, AppUser.normalizeEmail(request.email()))) {
            throw duplicateEmail();
        }
        String password = PasswordPolicy.generateTemporary();
        AppUser user = new AppUser(request.email(), passwordEncoder.encode(password), request.fullName(), assigned);
        user.expireTemporaryPasswordAt(clock.instant().plus(PasswordPolicy.TEMPORARY_LIFETIME));
        users.saveAndFlush(user);
        record(user, UserAction.CREATE, "Rôles : " + namesOf(assigned), actorId);
        return new TemporaryPasswordResponse(UserResponse.of(user), password);
    }

    @Transactional
    public UserResponse update(UUID id, UserRequest request, UUID actorId) {
        Set<AppRole> assigned = findRoles(request.roles());
        lockSuperAdmins();
        AppUser user = findAndLock(id);
        String email = AppUser.normalizeEmail(request.email());
        String fullName = request.fullName().strip();
        List<String> changes = new ArrayList<>();
        if (!fullName.equals(user.getFullName())) {
            changes.add("Nom : " + user.getFullName() + " → " + fullName);
        }
        if (!email.equals(user.getEmail())) {
            if (users.existsByTypeAndEmailAndIdNot(AccountType.ADMIN, email, id)) {
                throw duplicateEmail();
            }
            changes.add("E-mail : " + user.getEmail() + " → " + email);
        }
        if (!user.getRoles().equals(assigned)) {
            if (id.equals(actorId)) {
                throw ApiException.conflict("Vous ne pouvez pas changer vos propres rôles.");
            }
            if (assigned.stream().noneMatch(role -> role.getCode().equals(Roles.SUPER_ADMIN))) {
                requireAnotherSuperAdmin(user);
            }
            changes.add("Rôles : " + namesOf(user.getRoles()) + " → " + namesOf(assigned));
            user.assignRoles(assigned);
        }
        user.rename(email, fullName);
        if (!changes.isEmpty()) {
            record(user, UserAction.UPDATE, String.join("\n", changes), actorId);
        }
        return UserResponse.of(users.saveAndFlush(user));
    }

    /** Coupe aussitôt l'accès du compte. L'historique des avis garde son nom. */
    @Transactional
    public UserResponse deactivate(UUID id, UUID actorId) {
        if (id.equals(actorId)) {
            throw ApiException.conflict("Vous ne pouvez pas désactiver votre propre compte.");
        }
        lockSuperAdmins();
        AppUser user = findAndLock(id);
        if (user.isEnabled()) {
            requireAnotherSuperAdmin(user);
            user.disable();
            refreshTokens.revokeAll(id, clock.instant());
            record(user, UserAction.DEACTIVATE, null, actorId);
        }
        return UserResponse.of(users.saveAndFlush(user));
    }

    @Transactional
    public UserResponse reactivate(UUID id, UUID actorId) {
        AppUser user = findAndLock(id);
        if (!user.isEnabled()) {
            user.enable();
            record(user, UserAction.REACTIVATE, null, actorId);
        }
        return UserResponse.of(users.saveAndFlush(user));
    }

    /** Remplace le mot de passe par un mot de passe provisoire et ferme toutes les sessions du compte. */
    @Transactional
    public TemporaryPasswordResponse resetPassword(UUID id, UUID actorId) {
        if (id.equals(actorId)) {
            throw ApiException.conflict("Pour votre propre compte, utilisez le changement de mot de passe.");
        }
        AppUser user = findAndLock(id);
        String password = PasswordPolicy.generateTemporary();
        Instant now = clock.instant();
        user.changePassword(passwordEncoder.encode(password));
        user.expireTemporaryPasswordAt(now.plus(PasswordPolicy.TEMPORARY_LIFETIME));
        refreshTokens.revokeAll(id, now);
        record(user, UserAction.RESET_PASSWORD, null, actorId);
        return new TemporaryPasswordResponse(UserResponse.of(users.saveAndFlush(user)), password);
    }

    /** Deux SUPER_ADMIN qui se retirent leurs droits au même instant passent l'un après l'autre. */
    private void lockSuperAdmins() {
        roles.findAndLock(Roles.SUPER_ADMIN);
    }

    private void requireAnotherSuperAdmin(AppUser user) {
        if (user.isEnabled() && user.getRoleCodes().contains(Roles.SUPER_ADMIN)
                && !users.existsByRolesCodeAndEnabledTrueAndIdNot(Roles.SUPER_ADMIN, user.getId())) {
            throw ApiException.conflict("Il doit rester au moins un super administrateur actif.");
        }
    }

    private AppUser findAndLock(UUID id) {
        return users.findAndLock(id).filter(UserAdministrationService::isAdmin)
                .orElseThrow(UserAdministrationService::notFound);
    }

    private static boolean isAdmin(AppUser user) {
        return user.getType() == AccountType.ADMIN;
    }

    private Set<AppRole> findRoles(Set<String> codes) {
        Set<AppRole> found = new HashSet<>(roles.findByCodeIn(codes));
        if (found.size() != codes.size()) {
            throw ApiException.unknownReference("roles", "Ce rôle n'existe pas.");
        }
        return found;
    }

    private void record(AppUser user, UserAction action, String detail, UUID actorId) {
        events.save(new UserEvent(user.getId(), action, detail, Objects.requireNonNull(actorId), clock.instant()));
    }

    private static String namesOf(Set<AppRole> roles) {
        return roles.stream().map(AppRole::getNameFr).sorted().collect(Collectors.joining(", "));
    }

    private static ApiException notFound() {
        return ApiException.notFound("Ce compte est introuvable.");
    }

    private static ApiException duplicateEmail() {
        return ApiException.conflict("Un compte utilise déjà cette adresse e-mail.");
    }
}
