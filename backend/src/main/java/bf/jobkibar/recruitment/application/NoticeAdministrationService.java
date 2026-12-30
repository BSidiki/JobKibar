package bf.jobkibar.recruitment.application;

import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.hasValueIn;
import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.isCollected;
import static bf.jobkibar.recruitment.infrastructure.NoticeSpecifications.isComplete;

import bf.jobkibar.common.api.SortRules;
import bf.jobkibar.common.audit.AuditableEntity;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.common.exception.FieldViolation;
import bf.jobkibar.document.application.DocumentContent;
import bf.jobkibar.document.application.DocumentResponse;
import bf.jobkibar.document.application.DocumentService;
import bf.jobkibar.document.application.DocumentUpload;
import bf.jobkibar.identity.application.UserDirectory;
import bf.jobkibar.recruitment.domain.CollectedOrigin;
import bf.jobkibar.recruitment.domain.NoticeAction;
import bf.jobkibar.recruitment.domain.NoticeContent;
import bf.jobkibar.recruitment.domain.NoticeEvent;
import bf.jobkibar.recruitment.domain.NoticeStatus;
import bf.jobkibar.recruitment.domain.RecruitmentNotice;
import bf.jobkibar.recruitment.infrastructure.DuplicatePairs;
import bf.jobkibar.recruitment.infrastructure.NoticeEventRepository;
import bf.jobkibar.recruitment.infrastructure.RecruitmentNoticeRepository;
import bf.jobkibar.reference.application.ReferenceLookup;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Saisie, vérification et publication des avis. Chaque changement est inscrit dans l'historique. */
@Service
@Transactional(readOnly = true)
public class NoticeAdministrationService {

    private static final Set<String> SORTABLE = Set.of(
            "createdAt", "updatedAt", "publishedAt", "publicationDate", "deadline", "title", "status");
    private static final Set<String> HISTORY_SORTABLE = Set.of("createdAt");

    private final RecruitmentNoticeRepository notices;
    private final NoticeEventRepository events;
    private final ReferenceLookup references;
    private final UserDirectory users;
    private final DocumentService documents;
    private final DuplicatePairs duplicates;
    private final Clock clock;

    NoticeAdministrationService(RecruitmentNoticeRepository notices, NoticeEventRepository events,
            ReferenceLookup references, UserDirectory users, DocumentService documents,
            DuplicatePairs duplicates, Clock clock) {
        this.notices = notices;
        this.events = events;
        this.references = references;
        this.users = users;
        this.documents = documents;
        this.duplicates = duplicates;
        this.clock = clock;
    }

    public Page<NoticeResponse> search(
            NoticeSearchCriteria criteria, List<NoticeStatus> statuses, Boolean collected, Boolean complete,
            Pageable pageable) {
        Page<RecruitmentNotice> page = notices.findAll(
                hasValueIn("status", statuses).and(isCollected(collected)).and(isComplete(complete))
                        .and(criteria.toSpecification()),
                SortRules.restrict(pageable, SORTABLE));
        Map<UUID, String> names = namesOf(page.map(RecruitmentNotice::getValidatedBy).getContent());
        return page.map(notice -> NoticeResponse.of(notice, nameOf(names, notice.getValidatedBy())));
    }

    public Map<NoticeStatus, Long> countByStatus() {
        Map<NoticeStatus, Long> counts = new EnumMap<>(NoticeStatus.class);
        for (NoticeStatus status : NoticeStatus.values()) {
            counts.put(status, 0L);
        }
        notices.countByStatus().forEach(count -> counts.put(count.status(), count.notices()));
        return counts;
    }

    public NoticeResponse get(UUID id) {
        return toResponse(find(id));
    }

    public Page<NoticeEventResponse> history(UUID id, Pageable pageable) {
        find(id);
        Page<NoticeEvent> page = events.findByNoticeId(id, SortRules.restrict(pageable, HISTORY_SORTABLE));
        Map<UUID, String> names = namesOf(page.map(NoticeEvent::getActorId).getContent());
        return page.map(event -> NoticeEventResponse.of(event, nameOf(names, event.getActorId())));
    }

    /** Avis qui décrivent peut-être la même offre, cinq au plus. */
    public List<NoticeDuplicateResponse> possibleDuplicates(UUID id) {
        find(id);
        return notices.findPossibleDuplicates(id).stream().map(NoticeDuplicateResponse::of).toList();
    }

    /** Toutes les paires d'avis à comparer, les plus ressemblantes d'abord. Le tri demandé est ignoré. */
    public Page<DuplicatePairResponse> duplicatePairs(Pageable pageable) {
        List<DuplicatePairs.Pair> pairs = duplicates.find(pageable.getPageSize(), pageable.getOffset());
        Map<UUID, NoticeResponse> found = notices
                .findAllById(pairs.stream().flatMap(pair -> Stream.of(pair.firstId(), pair.secondId())).distinct().toList())
                .stream().collect(Collectors.toMap(RecruitmentNotice::getId, this::toResponse));
        List<DuplicatePairResponse> content = pairs.stream()
                .map(pair -> new DuplicatePairResponse(pair.samePage(), (int) Math.round(pair.likeness() * 100),
                        found.get(pair.firstId()), found.get(pair.secondId())))
                .toList();
        return new PageImpl<>(content, pageable, duplicates.count());
    }

    public long countDuplicatePairs() {
        return duplicates.count();
    }

    /** Deux avis comparés et jugés différents : la paire n'est plus proposée. Les avis ne changent pas. */
    @Transactional
    public void markDistinct(DistinctNoticesRequest request, UUID actorId) {
        if (request.firstId().equals(request.secondId())) {
            throw invalid("secondId", "SameNotice", "Choisissez deux avis différents.");
        }
        find(request.firstId());
        find(request.secondId());
        duplicates.markDistinct(request.firstId(), request.secondId(), actorId);
    }

    @Transactional
    public NoticeResponse create(NoticeRequest request, UUID actorId) {
        RecruitmentNotice notice = notices.saveAndFlush(new RecruitmentNotice(toContent(request, null)));
        record(notice, NoticeEvent.CREATE, null, null, actorId, now());
        return toResponse(notice);
    }

    /**
     * Enregistre en brouillon une offre trouvée par la collecte, sauf si elle est déjà connue. Le brouillon suit
     * ensuite le parcours normal : seul un administrateur peut le vérifier, le valider et le publier.
     *
     * @param reference        distingue plusieurs offres d'une même page ; facultatif
     * @param organizationName nom écrit par la source ; facultatif
     */
    @Transactional
    public CollectedNotice collect(NoticeRequest request, String reference, String organizationName) {
        return deposit(request, reference, organizationName, NoticeEvent.COLLECT, null, null);
    }

    /**
     * Comme {@link #collect}, pour une offre d'une liste importée par un administrateur.
     *
     * @param comment informations de la liste sans champ correspondant, gardées dans l'historique ; facultatif
     */
    @Transactional
    public CollectedNotice importOffer(NoticeRequest request, String organizationName, String comment, UUID actorId) {
        return deposit(request, null, organizationName, NoticeEvent.IMPORT,
                StringUtils.hasText(comment) ? comment.strip() : null, actorId);
    }

    /** Avis déjà enregistré pour cette page, quel que soit son statut. */
    public Optional<KnownOffer> knownOffer(String sourceUrl) {
        return notices.findKnownOffer(sourceUrl, "").map(notice -> {
            boolean draft = notice.getStatus() == NoticeStatus.BROUILLON;
            return new KnownOffer(notice.getId(), notice.getTitle(),
                    draft && notice.getOrganization() == null, draft && notice.getSource() == null);
        });
    }

    /** Renseigne l'organisme et la source d'un brouillon, sans rien remplacer. Renvoie faux si rien n'a changé. */
    @Transactional
    public boolean completeReferences(UUID id, UUID organizationId, UUID sourceId, UUID actorId) {
        RecruitmentNotice notice = find(id);
        requireEditable(notice);
        if (!notice.completeReferences(references.organization(organizationId, null),
                references.source(sourceId, null))) {
            return false;
        }
        notices.saveAndFlush(notice);
        record(notice, NoticeEvent.UPDATE, notice.getStatus(), "Complété par l'import d'une liste", actorId, now());
        return true;
    }

    private CollectedNotice deposit(NoticeRequest request, String reference, String organizationName,
            String action, String comment, UUID actorId) {
        String offerReference = StringUtils.hasText(reference) ? reference.strip() : null;
        var known = notices.findKnownOffer(request.sourceUrl(), offerReference == null ? "" : offerReference);
        if (known.isPresent()) {
            return new CollectedNotice(known.get().getId(), known.get().getTitle(), false);
        }
        if (request.deadline() != null && request.deadline().isBefore(LocalDate.now(clock))) {
            throw invalid("deadline", "DeadlinePassed", "La date limite de cette offre est déjà passée.");
        }
        Instant now = now();
        RecruitmentNotice notice = notices.saveAndFlush(new RecruitmentNotice(toContent(request, null),
                new CollectedOrigin(now, request.sourceUrl(), offerReference,
                        StringUtils.hasText(organizationName) ? organizationName.strip() : null)));
        record(notice, action, null, comment, actorId, now);
        return new CollectedNotice(notice.getId(), notice.getTitle(), true);
    }

    /** Texte original d'un avis, quel que soit son statut. */
    public NoticeOriginal original(UUID id) {
        return NoticeOriginal.of(find(id));
    }

    /** Inscrit dans l'historique une traduction enregistrée. L'avis lui-même ne change pas. */
    @Transactional
    public void recordTranslation(UUID id, boolean verified, UUID actorId) {
        RecruitmentNotice notice = find(id);
        record(notice, verified ? NoticeEvent.VERIFY_TRANSLATION : NoticeEvent.TRANSLATE,
                notice.getStatus(), null, actorId, now());
    }

    /** Brouillons déposés par la collecte pendant cette durée, jusqu'à maintenant. */
    public long countCollectedWithin(Duration period) {
        return notices.countCollectedSince(clock.instant().minus(period));
    }

    @Transactional
    public NoticeResponse update(UUID id, NoticeRequest request, UUID actorId) {
        if (request.version() == null) {
            throw invalid("version", "NotNull", "ne doit pas être nul");
        }
        RecruitmentNotice notice = find(id);
        requireVersion(notice, request.version());
        requireEditable(notice);
        notice.update(toContent(request, notice));
        if (notice.getStatus() != NoticeStatus.BROUILLON) {
            requireComplete(notice);
        }
        notices.saveAndFlush(notice);
        record(notice, NoticeEvent.UPDATE, notice.getStatus(), null, actorId, now());
        return toResponse(notice);
    }

    @Transactional
    public NoticeResponse transition(UUID id, NoticeTransitionRequest request, UUID actorId) {
        NoticeAction action = request.action();
        RecruitmentNotice notice = find(id);
        requireVersion(notice, request.version());
        NoticeStatus from = notice.getStatus();
        if (!action.isAllowedFrom(from)) {
            throw ApiException.conflict("L'action " + action + " est impossible au statut " + from + ".");
        }
        String comment = StringUtils.hasText(request.comment()) ? request.comment().strip() : null;
        if (action.isCommentRequired() && comment == null) {
            throw invalid("comment", "NotBlank", "Un motif est obligatoire pour cette action.");
        }
        if (action == NoticeAction.SUBMIT) {
            requireComplete(notice);
        }
        if (action.target() == NoticeStatus.PUBLIE && notice.isDeadlinePassed(LocalDate.now(clock))) {
            throw ApiException.conflict("La date limite de cet avis est passée : il ne peut pas être publié.");
        }
        Instant now = now();
        notice.apply(action, actorId, now);
        notices.saveAndFlush(notice);
        record(notice, action.name(), from, comment, actorId, now);
        return toResponse(notice);
    }

    public List<DocumentResponse> documents(UUID id) {
        find(id);
        return documents.list(id);
    }

    /** N'ouvre pas de transaction : joindre le stockage ne doit pas retenir une connexion à la base. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public DocumentContent openDocument(UUID id, UUID documentId) {
        return documents.open(id, documentId);
    }

    @Transactional
    public DocumentResponse addDocument(UUID id, long version, DocumentUpload upload, UUID actorId) {
        Instant now = now();
        RecruitmentNotice notice = changeDocuments(id, version, now);
        DocumentResponse document = documents.add(id, upload, actorId, now);
        record(notice, NoticeEvent.ADD_DOCUMENT, notice.getStatus(), document.fileName(), actorId, now);
        return document;
    }

    @Transactional
    public void removeDocument(UUID id, long version, UUID documentId, UUID actorId) {
        Instant now = now();
        RecruitmentNotice notice = changeDocuments(id, version, now);
        String fileName = documents.remove(id, documentId, actorId, now);
        record(notice, NoticeEvent.REMOVE_DOCUMENT, notice.getStatus(), fileName, actorId, now);
    }

    /** Mêmes règles que pour le texte : version relue et statut modifiable. */
    private RecruitmentNotice changeDocuments(UUID id, long version, Instant now) {
        RecruitmentNotice notice = find(id);
        requireVersion(notice, version);
        requireEditable(notice);
        if (notices.advanceVersion(id, version, now) == 0) {
            throw staleVersion();
        }
        return notice;
    }

    /** Passe au statut EXPIRE les avis publiés dont la date limite est dépassée. Renvoie leur nombre. */
    @Transactional
    public int expireOverdue() {
        List<RecruitmentNotice> overdue =
                notices.findByStatusAndDeadlineBefore(NoticeStatus.PUBLIE, LocalDate.now(clock));
        Instant now = now();
        for (RecruitmentNotice notice : overdue) {
            notice.expire();
            record(notice, NoticeEvent.EXPIRE, NoticeStatus.PUBLIE, null, null, now);
        }
        return overdue.size();
    }

    private NoticeContent toContent(NoticeRequest request, RecruitmentNotice current) {
        if (request.deadline() != null && request.publicationDate() != null
                && request.deadline().isBefore(request.publicationDate())) {
            throw invalid("deadline", "BeforePublicationDate",
                    "La date limite ne peut pas précéder la date de publication.");
        }
        return new NoticeContent(request.title(), request.description(), request.language(),
                references.organization(request.organizationId(),
                        current == null ? null : idOf(current.getOrganization())),
                references.country(request.countryId(), current == null ? null : idOf(current.getCountry())),
                references.category(request.categoryId(), current == null ? null : idOf(current.getCategory())),
                references.source(request.sourceId(), current == null ? null : idOf(current.getSource())),
                request.sourceUrl(), request.publicationDate(), request.type(), request.deadline(),
                request.positionCount(), request.educationLevel(), request.locality(), request.applicationUrl());
    }

    private static UUID idOf(AuditableEntity entity) {
        return entity == null ? null : entity.getId();
    }

    private RecruitmentNotice find(UUID id) {
        return notices.findById(id).orElseThrow(() -> ApiException.notFound("Cet avis est introuvable."));
    }

    private static void requireVersion(RecruitmentNotice notice, long version) {
        if (notice.getVersion() != version) {
            throw staleVersion();
        }
    }

    private static ApiException staleVersion() {
        return ApiException.conflict("Cet avis a été modifié depuis votre lecture. Rechargez-le.");
    }

    private static void requireEditable(RecruitmentNotice notice) {
        if (!notice.getStatus().isEditable()) {
            throw ApiException.conflict("Cet avis n'est pas modifiable au statut " + notice.getStatus()
                    + ". Repassez-le d'abord en brouillon si cette action est proposée.");
        }
    }

    private static void requireComplete(RecruitmentNotice notice) {
        List<FieldViolation> violations = notice.missingFields().stream()
                .map(field -> new FieldViolation(field, "NotNull", "Champ obligatoire avant la vérification."))
                .toList();
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
    }

    private static ApiException invalid(String field, String code, String message) {
        return ApiException.invalid(List.of(new FieldViolation(field, code, message)));
    }

    private void record(RecruitmentNotice notice, String action, NoticeStatus from, String comment,
            UUID actorId, Instant at) {
        events.save(new NoticeEvent(notice.getId(), action, from, notice.getStatus(), comment, actorId, at));
    }

    /** Précision de PostgreSQL : la valeur renvoyée est celle enregistrée. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private NoticeResponse toResponse(RecruitmentNotice notice) {
        UUID validator = notice.getValidatedBy();
        return NoticeResponse.of(notice, validator == null ? null : namesOf(List.of(validator)).get(validator));
    }

    private Map<UUID, String> namesOf(List<UUID> ids) {
        return users.fullNames(ids.stream().filter(Objects::nonNull).distinct().toList());
    }

    private static String nameOf(Map<UUID, String> names, UUID id) {
        return id == null ? null : names.get(id);
    }
}
