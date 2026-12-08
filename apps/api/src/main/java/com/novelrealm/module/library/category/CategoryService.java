package com.novelrealm.module.library.category;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.library.membership.LibraryMembershipService;
import com.novelrealm.platform.web.SelectionConflictException;

/**
 * The categories of a reader. The reader is the signed-in email, and every category touched is first loaded as one
 * of theirs: a category of another reader is not found.
 */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserDirectoryService userDirectory;
    private final NovelCatalogService novelCatalog;
    private final LibraryMembershipService memberships;

    CategoryService(
            CategoryRepository categoryRepository,
            UserDirectoryService userDirectory,
            NovelCatalogService novelCatalog,
            LibraryMembershipService memberships) {
        this.categoryRepository = categoryRepository;
        this.userDirectory = userDirectory;
        this.novelCatalog = novelCatalog;
        this.memberships = memberships;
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

        List<Long> ordered = categoryRepository.followedInOrder(userId);

        return categories.stream()
                .map(category -> toDetail(category, novels, ordered))
                .toList();
    }

    @Transactional(readOnly = true)
    CategoryDetailResponse getDetail(String email, Long categoryId) {
        return toDetail(requireOwnedCategory(email, categoryId));
    }

    @Transactional
    CategoryDetailResponse create(String email, String name) {
        Long userId = userDirectory.requireIdByEmail(email);

        memberships.lock(userId);

        if (categoryRepository.existsByUserIdAndName(userId, name)) {
            throw new CategoryNameAlreadyUsedException(name);
        }

        return toDetail(categoryRepository.save(new CategoryEntity(userId, name)));
    }

    /** Keeping the same name is no conflict: a category does not collide with itself. */
    @Transactional
    CategoryDetailResponse rename(String email, Long categoryId, String name) {
        memberships.lock(userDirectory.requireIdByEmail(email));
        CategoryEntity category = requireOwnedCategory(email, categoryId);
        boolean nameChanges = !category.getName().equals(name);

        if (nameChanges && categoryRepository.existsByUserIdAndName(category.getUserId(), name)) {
            throw new CategoryNameAlreadyUsedException(name);
        }

        category.setName(name);

        return toDetail(category);
    }

    @Transactional
    void delete(String email, Long categoryId, boolean onlyIfEmpty) {
        memberships.lock(userDirectory.requireIdByEmail(email));
        CategoryEntity category = requireOwnedCategory(email, categoryId);

        if (onlyIfEmpty && !category.getNovelIds().isEmpty()) {
            throw new SelectionConflictException("CATEGORY_NOT_EMPTY", "Le contenu de l’étagère a changé.");
        }

        categoryRepository.delete(category);
    }

    /** Adding a novel the category already holds changes nothing. */
    @Transactional
    CategoryDetailResponse addNovel(String email, Long categoryId, Long novelId) {
        long userId = userDirectory.requireIdByEmail(email);
        memberships.lock(userId);
        novelCatalog.requireNovel(novelId);
        memberships.ensureFollow(userId, novelId);
        CategoryEntity category = requireOwnedCategory(email, categoryId);
        category.addNovel(novelId);

        return toDetail(category);
    }

    /** Removing a novel the category does not hold changes nothing. */
    @Transactional
    void removeNovel(String email, Long categoryId, Long novelId) {
        memberships.lock(userDirectory.requireIdByEmail(email));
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
        return toDetail(category, novelCatalog.novelsByIds(category.getNovelIds()), categoryRepository.followedInOrder(category.getUserId()));
    }

    private static CategoryDetailResponse toDetail(CategoryEntity category, Map<Long, NovelResponse> novels, List<Long> ordered) {
        List<NovelResponse> shelved = ordered.stream().filter(category.getNovelIds()::contains)
                .map(novels::get)
                .filter(Objects::nonNull)
                .toList();
        return new CategoryDetailResponse(category.getId(), category.getName(), shelved);
    }
}
