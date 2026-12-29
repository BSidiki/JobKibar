package bf.jobkibar.recruitment.application;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.recruitment.infrastructure.FavoriteOrganizationRepository;
import bf.jobkibar.reference.application.ReferenceLookup;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Organismes suivis par un candidat. */
@Service
@Transactional(readOnly = true)
public class FavoriteOrganizationService {

    static final int MAX_ORGANIZATIONS = 50;

    private static final Set<String> SORTABLE = Set.of("createdAt");

    private final FavoriteOrganizationRepository favorites;
    private final PublicNoticeService notices;
    private final ReferenceLookup references;

    FavoriteOrganizationService(FavoriteOrganizationRepository favorites, PublicNoticeService notices,
            ReferenceLookup references) {
        this.favorites = favorites;
        this.notices = notices;
        this.references = references;
    }

    public Page<FavoriteOrganizationResponse> list(UUID userId, Pageable pageable) {
        var page = favorites.findByUserId(userId, SortRules.restrict(pageable, SORTABLE));
        Map<UUID, Long> open = notices.countByOrganization(
                page.getContent().stream().map(favorite -> favorite.getOrganization().getId()).toList());
        return page.map(favorite -> FavoriteOrganizationResponse.of(
                favorite, open.getOrDefault(favorite.getOrganization().getId(), 0L)));
    }

    /** Tous les organismes favoris : leur nombre est limité. */
    public List<UUID> organizationIds(UUID userId) {
        return favorites.findOrganizationIds(userId);
    }

    /** Date d'ajout de chaque organisme favori. */
    public Map<UUID, Instant> followedSince(UUID userId) {
        return favorites.findByUserId(userId).stream().collect(Collectors.toMap(
                favorite -> favorite.getOrganization().getId(), favorite -> favorite.getCreatedAt()));
    }

    /** Sans effet si l'organisme est déjà favori. */
    @Transactional
    public void add(UUID userId, UUID organizationId) {
        if (favorites.existsByUserIdAndOrganizationId(userId, organizationId)) {
            return;
        }
        if (!references.isActiveOrganization(organizationId)) {
            throw ApiException.notFound("Cet organisme est introuvable.");
        }
        if (favorites.countByUserId(userId) >= MAX_ORGANIZATIONS) {
            throw ApiException.conflict("Vous suivez déjà " + MAX_ORGANIZATIONS
                    + " organismes. Retirez-en avant d'en ajouter un autre.");
        }
        favorites.add(userId, organizationId);
    }

    @Transactional
    public void remove(UUID userId, UUID organizationId) {
        favorites.remove(userId, organizationId);
    }
}
