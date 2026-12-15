package com.novelrealm.module.reading.favorite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;

class ChapterFavoriteServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long USER_ID = 3L;
    private static final ChapterResponse CHAPTER = new ChapterResponse(21L, 7L, 7L, 4, "The Fourth", null, java.time.Instant.EPOCH);

    private final ChapterFavoriteRepository favoriteRepository = mock(ChapterFavoriteRepository.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final WorkMergeLogService mergeLog = mock(WorkMergeLogService.class);
    private final ChapterFavoriteService service =
            new ChapterFavoriteService(favoriteRepository, userDirectory, chapterCatalog, mergeLog);

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(USER_ID);
    }

    @Test
    void answersTheBookmarkOfAChapterBookmarkedAlready() {
        ChapterFavoriteEntity existing = new ChapterFavoriteEntity(USER_ID, CHAPTER.id());
        when(chapterCatalog.requireChapter(CHAPTER.id())).thenReturn(CHAPTER);
        when(favoriteRepository.findByUserIdAndChapterId(USER_ID, CHAPTER.id())).thenReturn(Optional.of(existing));

        ChapterFavoriteService.FavoriteAddition addition = service.add(EMAIL, CHAPTER.id());

        assertThat(addition).isEqualTo(new ChapterFavoriteService.FavoriteAddition(
                new ChapterFavoriteResponse(21L, 7L, 4, "The Fourth", existing.getFavoritedAt()), false));
        verify(favoriteRepository, never()).save(any());
    }

    @Test
    void describesAFavoriteWithItsChapter() {
        when(chapterCatalog.requireChapter(CHAPTER.id())).thenReturn(CHAPTER);
        when(favoriteRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        ChapterFavoriteService.FavoriteAddition addition = service.add(EMAIL, CHAPTER.id());
        ArgumentCaptor<ChapterFavoriteEntity> saved = ArgumentCaptor.forClass(ChapterFavoriteEntity.class);

        verify(favoriteRepository).save(saved.capture());
        assertThat(addition).isEqualTo(new ChapterFavoriteService.FavoriteAddition(
                new ChapterFavoriteResponse(21L, 7L, 4, "The Fourth", saved.getValue().getFavoritedAt()), true));
        verify(userDirectory).lockWriter(USER_ID);
    }

    @Test
    void refusesToRemoveAChapterNotFavorited() {
        when(favoriteRepository.findByUserIdAndChapterId(USER_ID, CHAPTER.id())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(EMAIL, CHAPTER.id()))
                .isInstanceOf(ChapterFavoriteNotFoundException.class);
        verify(favoriteRepository, never()).delete(any());
    }

    @Test
    void removesTheFavoriteOfTheReader() {
        ChapterFavoriteEntity favorite = new ChapterFavoriteEntity(USER_ID, CHAPTER.id());
        when(favoriteRepository.findByUserIdAndChapterId(USER_ID, CHAPTER.id())).thenReturn(Optional.of(favorite));

        service.remove(EMAIL, CHAPTER.id());

        verify(favoriteRepository).delete(favorite);
    }

    @Test
    void listsTheFavoritesOfTheWorkAMergeMovedTheNovelIntoInTheOrderOfTheQuery() {
        ChapterResponse other = new ChapterResponse(22L, 7L, 7L, 5, "The Fifth", null, java.time.Instant.EPOCH);
        when(mergeLog.currentWorkOf(3L)).thenReturn(7L);
        when(favoriteRepository.findInNovelNewestFirst(USER_ID, 7L)).thenReturn(List.of(
                new ChapterFavoriteEntity(USER_ID, other.id()), new ChapterFavoriteEntity(USER_ID, CHAPTER.id())));
        when(chapterCatalog.chaptersByIds(any())).thenReturn(Map.of(CHAPTER.id(), CHAPTER, other.id(), other));

        List<ChapterFavoriteResponse> favorites = service.listForNovel(EMAIL, 3L);

        assertThat(favorites).extracting(ChapterFavoriteResponse::title).containsExactly("The Fifth", "The Fourth");
    }
}
