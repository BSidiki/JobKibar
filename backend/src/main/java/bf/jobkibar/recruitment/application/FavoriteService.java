package bf.jobkibar.recruitment.application;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.recruitment.application.FavoriteResponse.Availability;
import bf.jobkibar.recruitment.domain.FavoriteNotice;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import bf.jobkibar.recruitment.infrastructure.FavoriteNoticeRepository;
import bf.jobkibar.recruitment.infrastructure.NoticeEventRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Avis gardés par un candidat. Un favori reste dans la liste quand l'avis n'est plus public. */
@Service
@Transactional(readOnly = true)
public class FavoriteService {

    static final int MAX_FAVORITES = 200;

    private static final Set<String> SORTABLE = Set.of("createdAt");

    private final FavoriteNoticeRepository favorites;
    private final PublicNoticeService publicNotices;
    private final VerifiedTranslations translations;
    private final NoticeEventRepository events;
    private final Clock clock;

    FavoriteService(FavoriteNoticeRepository favorites, PublicNoticeService publicNotices,
            VerifiedTranslations translations, NoticeEventRepository events, Clock clock) {
        this.favorites = favorites;
        this.publicNotices = publicNotices;
        this.translations = translations;
        this.events = events;
        this.clock = clock;
    }

    public Page<FavoriteResponse> list(UUID userId, Pageable pageable) {
        Page<FavoriteNotice> page = favorites.findByUserId(userId, SortRules.restrict(pageable, SORTABLE));
        Map<UUID, VerifiedTranslation> translated =
                translations.of(page.getContent().stream().map(FavoriteNotice::getNotice).toList());
        LocalDate today = LocalDate.now(clock);
        return page.map(favorite -> {
            RecruitmentNotice notice = favorite.getNotice();
            Availability availability = availabilityOf(notice, today);
            return new FavoriteResponse(notice.getId(), favorite.getCreatedAt(), availability,
                    availability == Availability.RETIRE
                            ? null : PublicNoticeSummary.of(notice, translated.get(notice.getId())));
        });
    }

    /** Avis favoris encore ouverts, avec ce qui leur est arrivé depuis leur ajout. */
    public List<WatchedNotice> watched(UUID userId) {
        List<FavoriteNotice> open = favorites.findByUserId(userId, PageRequest.of(0, MAX_FAVORITES)).stream()
                .filter(favorite -> availabilityOf(favorite.getNotice(), LocalDate.now(clock)) == Availability.OUVERT)
                .toList();
        Map<UUID, VerifiedTranslation> translated =
                translations.of(open.stream().map(FavoriteNotice::getNotice).toList());
        Set<UUID> documentsChanged = events.findFavoritesWithNewDocuments(userId);
        return open.stream().map(favorite -> {
            RecruitmentNotice notice = favorite.getNotice();
            boolean corrected = notice.getPublishedAt().isAfter(favorite.getCreatedAt());
            return new WatchedNotice(PublicNoticeSummary.of(notice, translated.get(notice.getId())),
                    favorite.getCreatedAt(), corrected ? notice.getPublishedAt() : null,
                    documentsChanged.contains(notice.getId()));
        }).toList();
    }

    /** Tous les avis favoris : leur nombre est limité. */
    public List<UUID> noticeIds(UUID userId) {
        return favorites.findNoticeIds(userId);
    }

    /** Sans effet si l'avis est déjà favori. Seul un avis visible du public peut être ajouté. */
    @Transactional
    public void add(UUID userId, UUID noticeId) {
        if (favorites.existsByUserIdAndNoticeId(userId, noticeId)) {
            return;
        }
        publicNotices.get(noticeId);
        if (favorites.countByUserId(userId) >= MAX_FAVORITES) {
            throw ApiException.conflict("Vous avez déjà " + MAX_FAVORITES
                    + " favoris. Retirez-en avant d'en ajouter un autre.");
        }
        favorites.add(userId, noticeId);
    }

    @Transactional
    public void remove(UUID userId, UUID noticeId) {
        favorites.remove(userId, noticeId);
    }

    /** Un avis EXPIRE vient toujours de PUBLIE et ne se modifie pas : son contenu a déjà été public. */
    private static Availability availabilityOf(RecruitmentNotice notice, LocalDate today) {
        return switch (notice.getStatus()) {
            case PUBLIE -> notice.isDeadlinePassed(today) ? Availability.EXPIRE : Availability.OUVERT;
            case EXPIRE -> Availability.EXPIRE;
            default -> Availability.RETIRE;
        };
    }
}
