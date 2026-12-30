package bf.jobkibar.candidacy.application;

import bf.jobkibar.candidacy.domain.Candidacy;
import bf.jobkibar.candidacy.domain.CandidacyReply;
import bf.jobkibar.candidacy.domain.CandidacyStatus;
import bf.jobkibar.candidacy.infrastructure.CandidacyRepository;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.ErrorCode;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.recruitment.application.PublicNoticeDetail;
import bf.jobkibar.recruitment.application.PublicNoticeService;
import bf.jobkibar.recruitment.application.TrackedNotice;
import bf.jobkibar.subscription.application.PremiumAccess;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Suivi réservé aux abonnés Premium. Après l'abonnement, il reste lisible et effaçable : ce sont les notes de la personne. */
@Service
@Transactional(readOnly = true)
public class CandidacyService {

    static final int MAX_CANDIDACIES = 300;

    private final CandidacyRepository candidacies;
    private final PublicNoticeService notices;
    private final PremiumAccess premium;
    private final Clock clock;

    CandidacyService(CandidacyRepository candidacies, PublicNoticeService notices, PremiumAccess premium,
            Clock clock) {
        this.candidacies = candidacies;
        this.notices = notices;
        this.premium = premium;
        this.clock = clock;
    }

    /**
     * Toutes les candidatures : leur nombre est limité.
     *
     * @param editable vrai pour un abonné Premium
     */
    public record Candidacies(boolean editable, List<CandidacyResponse> applications) {
    }

    /** De la plus récemment modifiée à la plus ancienne. */
    public Candidacies list(UUID userId) {
        List<Candidacy> found = candidacies.findByUserIdOrderByUpdatedAtDescIdAsc(userId);
        Map<UUID, TrackedNotice> tracked = notices.tracked(found.stream().map(Candidacy::getNoticeId).toList());
        return new Candidacies(premium.isPremium(userId), found.stream()
                .map(candidacy -> CandidacyResponse.of(candidacy, tracked.get(candidacy.getNoticeId())))
                .toList());
    }

    /** Commence le suivi d'un avis public, ou met à jour un suivi existant, même si l'avis n'est plus public. */
    @Transactional
    public void save(UUID userId, UUID noticeId, CandidacyRequest request) {
        if (!premium.isPremium(userId)) {
            throw new ApiException(ErrorCode.PREMIUM_REQUIRED);
        }
        validateDates(request);
        Candidacy candidacy = candidacies.findByUserIdAndNoticeId(userId, noticeId)
                .orElseGet(() -> start(userId, noticeId));
        candidacy.moveTo(request.status(), request.date());
        if (request.status() == CandidacyStatus.ENTRETIEN) {
            candidacy.setInterviewDetails(request.interviewTime(), strip(request.interviewPlace()));
        }
        candidacy.setNote(strip(request.note()));
        if (request.replies() != null) {
            candidacy.setReplies(request.replies().stream()
                    .map(reply -> new CandidacyReply(reply.kind(), reply.receivedOn(), strip(reply.message())))
                    .sorted(Comparator.comparing(CandidacyReply::receivedOn))
                    .toList());
        }
        candidacies.save(candidacy);
    }

    @Transactional
    public void remove(UUID userId, UUID noticeId) {
        candidacies.deleteByUserIdAndNoticeId(userId, noticeId);
    }

    private Candidacy start(UUID userId, UUID noticeId) {
        PublicNoticeDetail notice = notices.get(noticeId);
        if (candidacies.countByUserId(userId) >= MAX_CANDIDACIES) {
            throw ApiException.conflict("Vous suivez déjà " + MAX_CANDIDACIES
                    + " candidatures. Retirez-en avant d'en ajouter une autre.");
        }
        return new Candidacy(userId, noticeId, notice.title(), notice.organization().name());
    }

    /** Seul un entretien peut être à venir. Un jour de marge : il est déjà demain au Niger à 23 h UTC. */
    private void validateDates(CandidacyRequest request) {
        LocalDate latest = LocalDate.now(clock).plusDays(1);
        if (request.replies() != null
                && request.replies().stream().anyMatch(reply -> reply.receivedOn().isAfter(latest))) {
            throw invalidDate("replies", "PastOrPresent", "La date d'un message reçu est dans le futur.");
        }
        if (request.status() == CandidacyStatus.A_ENVOYER) {
            return;
        }
        if (request.date() == null) {
            throw invalidDate("date", "NotNull", "Indiquez la date de cette étape.");
        }
        if (request.status() != CandidacyStatus.ENTRETIEN && request.date().isAfter(latest)) {
            throw invalidDate("date", "PastOrPresent", "Cette date est dans le futur.");
        }
    }

    private static ApiException invalidDate(String field, String code, String message) {
        return ApiException.invalid(List.of(new FieldViolation(field, code, message)));
    }

    private static String strip(String text) {
        return StringUtils.hasText(text) ? text.strip() : null;
    }
}
