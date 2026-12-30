package bf.jobkibar.payment.application;

import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.payment.domain.Deposit;
import bf.jobkibar.payment.domain.DepositAccount;
import bf.jobkibar.payment.domain.DepositSender;
import bf.jobkibar.payment.domain.DepositStatus;
import bf.jobkibar.payment.domain.Payment;
import bf.jobkibar.payment.domain.PaymentStatus;
import bf.jobkibar.payment.infrastructure.DepositRepository;
import bf.jobkibar.payment.infrastructure.DepositSenderRepository;
import bf.jobkibar.payment.infrastructure.PaymentRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Paiement par dépôt direct : le candidat envoie l'argent sur un numéro de JobKibar, déclare sa transaction, et un
 * administrateur la compare au relevé de l'opérateur. Seule cette validation confirme le paiement, jamais la capture.
 */
@Service
@Transactional(readOnly = true)
public class DepositService {

    /** Prestataire enregistré avec ces paiements. */
    public static final String PROVIDER = "depot";

    /** Temps laissé pour déposer puis déclarer. Une déclaration attend ensuite aussi longtemps qu'il le faut. */
    static final Duration PATIENCE = Duration.ofDays(7);
    /** Déclarations acceptées pour un même paiement, la première comprise. */
    static final int MAX_DECLARATIONS = 5;
    /** La page réduit la capture avant de l'envoyer ; le serveur web refuse plus de 1 Mo. */
    static final int MAX_PROOF_SIZE = 900_000;
    private static final int CLOSED_PER_RUN = 100;

    private static final Pattern PHONE = Pattern.compile("\\+[1-9][0-9]{7,14}");
    /** Lettres, chiffres et ponctuation courante, avec au moins un chiffre. */
    private static final Pattern TRANSACTION_ID = Pattern.compile("(?=.*[0-9])[A-Za-z0-9][A-Za-z0-9._/-]{4,38}[A-Za-z0-9]");
    private static final List<DepositStatus> TAKEN = List.of(DepositStatus.A_VERIFIER, DepositStatus.VALIDE);

    private final DepositRepository deposits;
    private final DepositSenderRepository senders;
    private final PaymentRepository payments;
    private final DepositAccountService accounts;
    private final PaymentService paymentService;
    private final PaymentConfirmation confirmation;
    private final AuditTrail audit;
    private final TransactionTemplate transaction;
    private final Clock clock;

    DepositService(DepositRepository deposits, DepositSenderRepository senders, PaymentRepository payments,
            DepositAccountService accounts, PaymentService paymentService, PaymentConfirmation confirmation,
            AuditTrail audit, TransactionTemplate transaction, Clock clock) {
        this.deposits = deposits;
        this.senders = senders;
        this.payments = payments;
        this.accounts = accounts;
        this.paymentService = paymentService;
        this.confirmation = confirmation;
        this.audit = audit;
        this.transaction = transaction;
        this.clock = clock;
    }

    /** Enregistre un paiement à faire sur ce numéro. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Payment create(UUID userId, BigDecimal amount, UUID accountId) {
        DepositAccount account = accounts.requireOpen(accountId);
        Payment payment = paymentService.start(userId, amount, account.getMethod(), PROVIDER);
        deposits.save(new Deposit(payment.getId(), account));
        return payment;
    }

    /** Dépôts de ces paiements ; un paiement en ligne n'en a pas. */
    public Map<UUID, DepositDetails> detailsOf(Collection<UUID> paymentIds) {
        return deposits.findByPaymentIdIn(paymentIds).stream()
                .collect(Collectors.toMap(Deposit::getPaymentId, DepositDetails::of));
    }

    /** Dernier refus que la personne n'a pas encore corrigé. */
    public Optional<Instant> lastRefusal(UUID userId) {
        return deposits.findLastRefusal(userId);
    }

    @Transactional
    public void declare(UUID userId, String reference, DepositDeclaration declaration) {
        String phone = declaration.senderPhone() == null ? "" : declaration.senderPhone().strip();
        String transactionId = declaration.transactionId() == null
                ? "" : declaration.transactionId().replaceAll("\\s", "");
        byte[] proof = declaration.proof() == null || declaration.proof().length == 0 ? null : declaration.proof();
        check(phone, transactionId, proof);

        Payment payment = payments.lockByReference(reference).filter(found -> userId.equals(found.getUserId()))
                .orElseThrow(DepositService::unknown);
        Deposit deposit = deposits.findByPaymentId(payment.getId()).orElseThrow(DepositService::unknown);
        if (!deposit.canBeDeclared() || payment.getStatus() == PaymentStatus.EXPIRE) {
            throw ApiException.conflict(payment.getStatus() == PaymentStatus.EXPIRE
                    ? "Cette demande a expiré. Commencez-en une nouvelle : l'identifiant de votre transaction reste valable."
                    : "Ce dépôt est déjà déclaré.");
        }
        if (deposit.getDeclarations() >= MAX_DECLARATIONS) {
            throw ApiException.conflict("Trop de corrections pour cette demande. Contactez JobKibar.");
        }
        if (deposits.existsByTransactionKeyAndStatusIn(Deposit.keyOf(transactionId), TAKEN)) {
            throw ApiException.conflict("Cette transaction a déjà été déclarée. Vérifiez l'identifiant.");
        }
        deposit.declare(transactionId, clock.instant());
        deposits.saveAndFlush(deposit);
        payment.reopen();
        senders.save(new DepositSender(deposit.getId(), userId, phone, proof));
    }

    /** L'argent est sur le relevé : le paiement est confirmé et ce qui a été acheté s'ouvre. */
    @Transactional
    public void validate(UUID depositId, UUID actorId) {
        Decision decision = lock(depositId);
        Instant now = clock.instant();
        decision.deposit.validate(actorId, now);
        decision.payment.confirm(now);
        confirmation.paid(decision.payment.getId());
        close(decision, "VALIDATE_DEPOSIT", null, actorId);
    }

    @Transactional
    public void refuse(UUID depositId, String reason, UUID actorId) {
        Decision decision = lock(depositId);
        decision.deposit.refuse(reason.strip(), actorId, clock.instant());
        decision.payment.close(PaymentStatus.ECHOUE);
        close(decision, "REFUSE_DEPOSIT", reason.strip(), actorId);
    }

    public byte[] proof(UUID depositId) {
        return senders.findById(depositId).map(DepositSender::getProof)
                .orElseThrow(() -> ApiException.notFound("Aucune capture pour ce dépôt."));
    }

    /** Clôt les demandes restées sans déclaration. La personne peut toujours en commencer une autre. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public void closeForgotten() {
        for (String reference : deposits.findForgotten(clock.instant().minus(PATIENCE), Limit.of(CLOSED_PER_RUN))) {
            transaction.executeWithoutResult(status -> payments.lockByReference(reference)
                    .filter(payment -> deposits.findByPaymentId(payment.getId())
                            .filter(deposit -> deposit.getStatus() == DepositStatus.ATTENDU).isPresent())
                    .ifPresent(payment -> payment.close(PaymentStatus.EXPIRE)));
        }
    }

    /** Verrouille le paiement avant de lire le dépôt : deux administrateurs ne décident pas en même temps. */
    private Decision lock(UUID depositId) {
        String reference = payments.findReferenceOfDeposit(depositId)
                .orElseThrow(() -> ApiException.notFound("Ce dépôt est introuvable."));
        Payment payment = payments.lockByReference(reference).orElseThrow();
        Deposit deposit = deposits.findByPaymentId(payment.getId()).orElseThrow();
        if (deposit.getStatus() != DepositStatus.A_VERIFIER) {
            throw ApiException.conflict("Ce dépôt a déjà été traité. Rechargez la page.");
        }
        return new Decision(payment, deposit);
    }

    private void close(Decision decision, String action, String reason, UUID actorId) {
        senders.findById(decision.deposit.getId()).ifPresent(DepositSender::forgetProof);
        Payment payment = decision.payment;
        audit.record(AuditSubject.PAYMENT, payment.getId(), payment.getReference(), action,
                payment.getMethod().label() + ", " + payment.getAmount().toBigInteger() + " FCFA, transaction "
                        + decision.deposit.getTransactionId() + (reason == null ? "" : "\n" + reason), actorId);
    }

    private static void check(String phone, String transactionId, byte[] proof) {
        List<FieldViolation> violations = new ArrayList<>();
        if (!PHONE.matcher(phone).matches()) {
            violations.add(new FieldViolation("senderPhone", "Pattern",
                    "Numéro international attendu, par exemple +22670123456."));
        }
        if (!TRANSACTION_ID.matcher(transactionId).matches()) {
            violations.add(new FieldViolation("transactionId", "Pattern",
                    "Identifiant attendu tel que l'opérateur l'a donné : 6 à 40 lettres et chiffres."));
        }
        if (proof != null && (proof.length > MAX_PROOF_SIZE || !isJpeg(proof))) {
            violations.add(new FieldViolation("proof", "NotJpeg", "Capture attendue en JPEG, de 900 Ko au plus."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
    }

    /** Le contenu fait foi, pas le type annoncé. */
    private static boolean isJpeg(byte[] content) {
        return content.length > 3 && (content[0] & 0xFF) == 0xFF && (content[1] & 0xFF) == 0xD8
                && (content[2] & 0xFF) == 0xFF;
    }

    private static ApiException unknown() {
        return ApiException.notFound("Ce dépôt est introuvable.");
    }

    private record Decision(Payment payment, Deposit deposit) {
    }
}
