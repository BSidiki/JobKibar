package bf.jobkibar.reference.application;

import bf.jobkibar.common.exception.ApiException;
import bf.jobkibar.reference.domain.Category;
import bf.jobkibar.reference.infrastructure.CategoryRepository;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categories;

    CategoryService(CategoryRepository categories) {
        this.categories = categories;
    }

    public Page<PublicReferenceResponse> listPublic(Pageable pageable) {
        return categories.findByActiveTrue(pageable)
                .map(entity -> new PublicReferenceResponse(entity.getCode(), entity.getNameFr(), entity.getNameEn()));
    }

    public Page<CategoryResponse> list(Pageable pageable) {
        return categories.findAll(pageable).map(CategoryResponse::of);
    }

    public CategoryResponse get(UUID id) {
        return CategoryResponse.of(find(id));
    }

    @Transactional
    public CategoryResponse create(CategoryCreateRequest request) {
        if (categories.existsByCode(request.code())) {
            throw ApiException.conflict("Une catégorie porte déjà ce code.");
        }
        return CategoryResponse.of(categories.saveAndFlush(
                new Category(request.code(), request.nameFr(), request.nameEn(), request.active())));
    }

    @Transactional
    public CategoryResponse update(UUID id, CategoryUpdateRequest request) {
        Category entity = find(id);
        entity.update(request.nameFr(), request.nameEn(), request.active());
        return CategoryResponse.of(categories.saveAndFlush(entity));
    }

    private Category find(UUID id) {
        return categories.findById(id).orElseThrow(() -> ApiException.notFound("Cette catégorie est introuvable."));
    }
}
