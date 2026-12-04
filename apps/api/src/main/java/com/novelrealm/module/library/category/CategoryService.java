package com.novelrealm.module.library.category;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;

/**
 * The categories of a reader. The reader is the signed-in email, and every category touched is first loaded as one
 * of theirs: a category of another reader is not found.
 */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserDirectoryService userDirectory;
    private final NovelCatalogService novelCatalog;

    CategoryService(
            CategoryRepository categoryRepository,
            UserDirectoryService userDirectory,
            NovelCatalogService novelCatalog) {
        this.categoryRepository = categoryRepository;
        this.userDirectory = userDirectory;
        this.novelCatalog = novelCatalog;
    }

    @Transactional(readOnly = true)
    List<CategoryDetailResponse> listForUser(String email) {
        Long userId = userDirectory.requireIdByEmail(email);
        List<CategoryEntity> categories = categoryRepository.findByUserIdOrderByNameAsc(userId);

        List<Long> novelIds = categories.stream()
                .flatMap(category -> category.getNovelIds().stream())
                .distinct()
                .toList();
        Map<Long, NovelResponse> novels = novelCatalog.novelsByIds(novelIds);

        return categories.stream()
                .map(category -> toDetail(category, novels))
                .toList();
    }

    @Transactional(readOnly = true)
    CategoryDetailResponse getDetail(String email, Long categoryId) {
        return toDetail(requireOwnedCategory(email, categoryId));
    }

    @Transactional
    CategoryDetailResponse create(String email, String name) {
        Long userId = userDirectory.requireIdByEmail(email);

        if (categoryRepository.existsByUserIdAndName(userId, name)) {
            throw new CategoryNameAlreadyUsedException(name);
        }

        return toDetail(categoryRepository.save(new CategoryEntity(userId, name)));
    }

    /** Keeping the same name is no conflict: a category does not collide with itself. */
    @Transactional
    CategoryDetailResponse rename(String email, Long categoryId, String name) {
        CategoryEntity category = requireOwnedCategory(email, categoryId);
        boolean nameChanges = !category.getName().equals(name);

        if (nameChanges && categoryRepository.existsByUserIdAndName(category.getUserId(), name)) {
            throw new CategoryNameAlreadyUsedException(name);
        }

        category.setName(name);

        return toDetail(category);
    }

    @Transactional
    void delete(String email, Long categoryId) {
        categoryRepository.delete(requireOwnedCategory(email, categoryId));
    }

    /** Adding a novel the category already holds changes nothing. */
    @Transactional
    CategoryDetailResponse addNovel(String email, Long categoryId, Long novelId) {
        CategoryEntity category = requireOwnedCategory(email, categoryId);
        novelCatalog.requireNovel(novelId);
        category.addNovel(novelId);

        return toDetail(category);
    }

    /** Removing a novel the category does not hold changes nothing. */
    @Transactional
    void removeNovel(String email, Long categoryId, Long novelId) {
        CategoryEntity category = requireOwnedCategory(email, categoryId);
        novelCatalog.requireNovel(novelId);
        category.removeNovel(novelId);
    }

    /** A category holds only followed novels: a novel leaving the library leaves every category of the reader. */
    @Transactional
    public void removeNovelFromAllCategories(Long userId, Long novelId) {
        categoryRepository.findByUserIdOrderByNameAsc(userId)
                .forEach(category -> category.removeNovel(novelId));
    }

    private CategoryEntity requireOwnedCategory(String email, Long categoryId) {
        Long userId = userDirectory.requireIdByEmail(email);

        return categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> new CategoryNotFoundException(categoryId));
    }

    private CategoryDetailResponse toDetail(CategoryEntity category) {
        return toDetail(category, novelCatalog.novelsByIds(category.getNovelIds()));
    }

    private static CategoryDetailResponse toDetail(CategoryEntity category, Map<Long, NovelResponse> novels) {
        List<NovelResponse> shelved = category.getNovelIds().stream()
                .map(novels::get)
                .filter(Objects::nonNull)
                .toList();
        return new CategoryDetailResponse(category.getId(), category.getName(), shelved);
    }
}
