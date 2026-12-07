package com.novelrealm.module.library.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.library.membership.LibraryMembershipService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelNotFoundException;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;

class CategoryServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long USER_ID = 3L;
    private static final long CATEGORY_ID = 11L;
    private static final NovelResponse NOVEL = new NovelResponse(
            7L, "Title", "Author", "Description", null, NovelStatus.ONGOING, Instant.EPOCH);

    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final NovelCatalogService novelCatalog = mock(NovelCatalogService.class);
    private final CategoryService service = new CategoryService(categoryRepository, userDirectory, novelCatalog, mock(LibraryMembershipService.class));

    @Test
    void listsEachCategoryWithItsNovels() {
        CategoryEntity shelf = stored(new CategoryEntity(USER_ID, "Shelf"));
        shelf.addNovel(NOVEL.id());
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(USER_ID);
        when(categoryRepository.findByUserIdOrderByNameAsc(USER_ID)).thenReturn(List.of(shelf));
        when(categoryRepository.followedInOrder(USER_ID)).thenReturn(List.of(NOVEL.id()));
        when(novelCatalog.novelsByIds(List.of(NOVEL.id()))).thenReturn(Map.of(NOVEL.id(), NOVEL));

        List<CategoryDetailResponse> categories = service.listForUser(EMAIL);

        assertThat(categories).singleElement().satisfies(category -> {
            assertThat(category.name()).isEqualTo("Shelf");
            assertThat(category.novels()).containsExactly(NOVEL);
        });
    }

    @Test
    void refusesToRenameACategoryToTheNameOfAnother() {
        ownedCategory(new CategoryEntity(USER_ID, "Old"));
        when(categoryRepository.existsByUserIdAndName(USER_ID, "Taken")).thenReturn(true);

        assertThatThrownBy(() -> service.rename(EMAIL, CATEGORY_ID, "Taken"))
                .isInstanceOf(CategoryNameAlreadyUsedException.class);
    }

    @Test
    void keepsTheNameOfACategoryWithoutAConflict() {
        CategoryEntity shelf = stored(new CategoryEntity(USER_ID, "Same"));
        ownedCategory(shelf);
        when(categoryRepository.existsByUserIdAndName(USER_ID, "Same")).thenReturn(true);

        CategoryDetailResponse renamed = service.rename(EMAIL, CATEGORY_ID, "Same");

        assertThat(renamed.name()).isEqualTo("Same");
    }

    @Test
    void refusesANovelTheCatalogDoesNotHold() {
        CategoryEntity shelf = new CategoryEntity(USER_ID, "Shelf");
        ownedCategory(shelf);
        when(novelCatalog.requireNovel(99L)).thenThrow(new NovelNotFoundException(99L));

        assertThatThrownBy(() -> service.addNovel(EMAIL, CATEGORY_ID, 99L))
                .isInstanceOf(NovelNotFoundException.class);
        assertThat(shelf.getNovelIds()).isEmpty();
    }

    @Test
    void hidesTheCategoryOfAnotherReader() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(USER_ID);
        when(categoryRepository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getDetail(EMAIL, CATEGORY_ID)).isInstanceOf(CategoryNotFoundException.class);
        assertThatThrownBy(() -> service.delete(EMAIL, CATEGORY_ID, true)).isInstanceOf(CategoryNotFoundException.class);
    }

    @Test
    void takesANovelOutOfEveryCategoryOfTheReader() {
        CategoryEntity shelf = new CategoryEntity(USER_ID, "Shelf");
        shelf.addNovel(NOVEL.id());
        shelf.addNovel(8L);
        CategoryEntity other = new CategoryEntity(USER_ID, "Other");
        other.addNovel(NOVEL.id());
        when(categoryRepository.findByUserIdOrderByNameAsc(USER_ID)).thenReturn(List.of(shelf, other));

        service.removeNovelFromAllCategories(USER_ID, NOVEL.id());

        assertThat(shelf.getNovelIds()).containsExactly(8L);
        assertThat(other.getNovelIds()).isEmpty();
    }

    /** The category with the id the database gives it on insert. */
    private static CategoryEntity stored(CategoryEntity category) {
        ReflectionTestUtils.setField(category, "id", CATEGORY_ID);

        return category;
    }

    private void ownedCategory(CategoryEntity category) {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(USER_ID);
        when(categoryRepository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
        when(novelCatalog.novelsByIds(any())).thenReturn(Map.of());
    }
}
