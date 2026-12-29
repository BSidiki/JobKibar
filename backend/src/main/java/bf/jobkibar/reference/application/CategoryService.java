package bf.jobkibar.reference.application;

import bf.jobkibar.common.audit.AuditSubject;
import bf.jobkibar.common.audit.AuditTrail;
import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.reference.domain.Category;
import bf.jobkibar.reference.infrastructure.CategoryRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categories;
    private final AuditTrail audit;

    CategoryService(CategoryRepository categories, AuditTrail audit) {
        this.categories = categories;
        this.audit = audit;
    }

    public Page<PublicReferenceResponse> listPublic(Pageable pageable) {
        return categories.findByActiveTrue(pageable).map(PublicReferenceResponse::of);
    }

    public Page<CategoryResponse> list(Pageable pageable) {
        return categories.findAll(pageable).map(CategoryResponse::of);
    }

    public CategoryResponse get(UUID id) {
        return CategoryResponse.of(find(id));
    }

    @Transactional
    public CategoryResponse create(CategoryCreateRequest request, UUID actorId) {
        if (categories.existsByCode(request.code())) {
            throw ApiException.conflict("Une catégorie porte déjà ce code.");
        }
        Category created = categories.saveAndFlush(
                new Category(request.code(), request.nameFr(), request.nameEn(), request.active()));
        audit.created(AuditSubject.CATEGORY, created.getId(), created.getNameFr(), valuesOf(created), actorId);
        return CategoryResponse.of(created);
    }

    @Transactional
    public CategoryResponse update(UUID id, CategoryUpdateRequest request, UUID actorId) {
        Category entity = find(id);
        Map<String, String> before = valuesOf(entity);
        entity.update(request.nameFr(), request.nameEn(), request.active());
        categories.saveAndFlush(entity);
        audit.updated(AuditSubject.CATEGORY, id, entity.getNameFr(), before, valuesOf(entity), actorId);
        return CategoryResponse.of(entity);
    }

    /** Valeurs suivies par le journal, par libellé. */
    private static Map<String, String> valuesOf(Category entity) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("Code", entity.getCode());
        values.put("Nom français", entity.getNameFr());
        values.put("Nom anglais", entity.getNameEn());
        values.put("Actif", entity.isActive() ? "oui" : "non");
        return values;
    }

    private Category find(UUID id) {
        return categories.findById(id).orElseThrow(() -> ApiException.notFound("Cette catégorie est introuvable."));
    }
}
