package bf.jobkibar.payment.application;

import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.payment.domain.DepositAccount;
import bf.jobkibar.payment.infrastructure.DepositAccountRepository;
import bf.jobkibar.reference.application.ReferenceLookup;
import bf.jobkibar.reference.domain.Country;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Numéros où les candidats déposent leur paiement. Un numéro ne se supprime pas : on le retire. */
@Service
@Transactional(readOnly = true)
public class DepositAccountService {

    /** Pays par nom, puis opérateurs dans l'ordre de {@link bf.jobkibar.payment.domain.PaymentMethod}, Orange Money d'abord. */
    private static final Comparator<DepositAccount> ORDER = Comparator
            .comparing((DepositAccount account) -> account.getCountry().getNameFr())
            .thenComparing(DepositAccount::getMethod);

    private final DepositAccountRepository accounts;
    private final ReferenceLookup references;
    private final PaymentService payments;
    private final AuditTrail audit;

    DepositAccountService(DepositAccountRepository accounts, ReferenceLookup references, PaymentService payments,
            AuditTrail audit) {
        this.accounts = accounts;
        this.references = references;
        this.payments = payments;
        this.audit = audit;
    }

    /** Dépôts possibles maintenant, par pays. */
    public List<DepositOption> options() {
        return accounts.findOpen().stream().filter(this::isOpen).sorted(ORDER).map(DepositOption::of).toList();
    }

    public boolean isAnyOpen() {
        return !options().isEmpty();
    }

    DepositAccount requireOpen(UUID id) {
        return accounts.findById(id).filter(this::isOpen)
                .orElseThrow(() -> ApiException.notFound("Ce moyen de paiement n'est plus proposé."));
    }

    public List<DepositAccountResponse> list() {
        return accounts.findAllOldestFirst().stream().sorted(ORDER).map(this::respond).toList();
    }

    @Transactional
    public DepositAccountResponse create(DepositAccountRequest request, UUID actorId) {
        Country country = references.countryByCode(request.countryCode());
        if (request.active() && accounts.existsByCountryIdAndMethodAndActiveTrue(country.getId(), request.method())) {
            throw alreadyActive();
        }
        DepositAccount created = accounts.saveAndFlush(new DepositAccount(
                country, request.method(), request.number(), request.holderName(), request.ussdCode(),
                request.active()));
        audit.created(AuditSubject.DEPOSIT_ACCOUNT, created.getId(), labelOf(created), valuesOf(created), actorId);
        return respond(created);
    }

    @Transactional
    public DepositAccountResponse update(UUID id, DepositAccountRequest request, UUID actorId) {
        DepositAccount account = accounts.findById(id)
                .orElseThrow(() -> ApiException.notFound("Ce numéro de dépôt est introuvable."));
        Country current = account.getCountry();
        Country country = current.getCode().equals(request.countryCode())
                ? current : references.countryByCode(request.countryCode());
        if (request.active()
                && accounts.existsByCountryIdAndMethodAndActiveTrueAndIdNot(country.getId(), request.method(), id)) {
            throw alreadyActive();
        }
        Map<String, String> before = valuesOf(account);
        account.update(country, request.method(), request.number(), request.holderName(), request.ussdCode(),
                request.active());
        accounts.saveAndFlush(account);
        audit.updated(AuditSubject.DEPOSIT_ACCOUNT, id, labelOf(account), before, valuesOf(account), actorId);
        return respond(account);
    }

    private boolean isOpen(DepositAccount account) {
        return account.isActive() && account.getCountry().isActive() && payments.isAllowed(account.getMethod());
    }

    private DepositAccountResponse respond(DepositAccount account) {
        return DepositAccountResponse.of(account, isOpen(account));
    }

    private static ApiException alreadyActive() {
        return ApiException.conflict("Un autre numéro de cet opérateur est déjà proposé dans ce pays. Retirez-le d'abord.");
    }

    private static String labelOf(DepositAccount account) {
        return account.getMethod().label() + ", " + account.getCountry().getNameFr();
    }

    /** Valeurs suivies par le journal, par libellé. */
    private static Map<String, String> valuesOf(DepositAccount account) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Pays", account.getCountry().getNameFr());
        values.put("Opérateur", account.getMethod().label());
        values.put("Numéro", account.getNumber());
        values.put("Titulaire", account.getHolderName());
        values.put("Code USSD", account.getUssdCode());
        values.put("Proposé", account.isActive() ? "oui" : "non");
        return values;
    }
}
