package bf.jobkibar.identity.application;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.identity.domain.AccountType;
import bf.jobkibar.identity.domain.AppUser;
import bf.jobkibar.identity.domain.CandidateState;
import bf.jobkibar.identity.domain.PhoneCountry;
import bf.jobkibar.identity.infrastructure.AppUserRepository;
import bf.jobkibar.identity.infrastructure.RefreshTokenRepository;
import bf.jobkibar.identity.infrastructure.UserSpecifications;
import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultation et suspension des comptes candidats par un SUPER_ADMIN. Il ne peut ni les créer, ni les modifier, ni les
 * supprimer : cela appartient au candidat. Le journal ne garde que l'identifiant du compte, jamais le nom.
 */
@Service
@Transactional(readOnly = true)
public class CandidateAdministrationService {

    private static final Set<String> SORTABLE = Set.of("fullName", "email", "lastLoginAt", "createdAt");
    private static final String LABEL = "Compte candidat";

    private final AppUserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final AuditTrail audit;
    private final Clock clock;

    CandidateAdministrationService(AppUserRepository users, RefreshTokenRepository refreshTokens, AuditTrail audit,
            Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.audit = audit;
        this.clock = clock;
    }

    public Page<CandidateResponse> search(String text, CandidateState state, PhoneCountry country, Pageable pageable) {
        Specification<AppUser> filter = Specification.allOf(UserSpecifications.hasType(AccountType.CANDIDATE),
                UserSpecifications.matches(text), UserSpecifications.isCandidateIn(state),
                UserSpecifications.hasPhoneFrom(country));
        return users.findAll(filter, SortRules.restrict(pageable, SORTABLE)).map(CandidateResponse::of);
    }

    public CandidateCounts counts() {
        return new CandidateCounts(count(null), count(CandidateState.ACTIF), count(CandidateState.NON_VERIFIE),
                count(CandidateState.SUSPENDU));
    }

    /** Coupe aussitôt l'accès et ferme toutes les sessions. Rien n'est effacé, et un abonnement continue de courir. */
    @Transactional
    public CandidateResponse suspend(UUID id, CandidateSuspensionRequest request, UUID actorId) {
        AppUser user = findAndLock(id);
        if (user.isEnabled()) {
            user.disable();
            refreshTokens.revokeAll(id, clock.instant());
            audit.record(AuditSubject.CANDIDATE, id, LABEL, "DEACTIVATE",
                    "Motif : " + request.reason().replace("\0", "").strip(), actorId);
        }
        return CandidateResponse.of(users.saveAndFlush(user));
    }

    @Transactional
    public CandidateResponse reactivate(UUID id, UUID actorId) {
        AppUser user = findAndLock(id);
        if (!user.isEnabled()) {
            user.enable();
            audit.record(AuditSubject.CANDIDATE, id, LABEL, "REACTIVATE", null, actorId);
        }
        return CandidateResponse.of(users.saveAndFlush(user));
    }

    private long count(CandidateState state) {
        return users.count(UserSpecifications.hasType(AccountType.CANDIDATE)
                .and(UserSpecifications.isCandidateIn(state)));
    }

    private AppUser findAndLock(UUID id) {
        return users.findAndLock(id).filter(user -> user.getType() == AccountType.CANDIDATE)
                .orElseThrow(() -> ApiException.notFound("Ce compte est introuvable."));
    }
}
