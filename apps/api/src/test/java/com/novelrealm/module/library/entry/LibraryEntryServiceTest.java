package com.novelrealm.module.library.entry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.edition.EditionNotFoundException;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.library.membership.LibraryMembershipService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;
import com.novelrealm.module.library.category.CategoryService;

class LibraryEntryServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long USER_ID = 3L;
    private static final long EDITION_ID = 11L;
    private static final NovelResponse NOVEL = new NovelResponse(
            7L, "Title", "Author", "Description", null, NovelStatus.ONGOING, Instant.EPOCH);

    private final LibraryEntryRepository entryRepository = mock(LibraryEntryRepository.class);
    private final CategoryService categoryService = mock(CategoryService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final NovelCatalogService novelCatalog = mock(NovelCatalogService.class);
    private final EditionService editions = mock(EditionService.class);
    private final LibraryEntryService service = new LibraryEntryService(entryRepository, categoryService,
            userDirectory, novelCatalog, editions, mock(LibraryMembershipService.class));

    @Test
    void theNewChaptersOfAnEditionConcernItsReadersAndThoseWhoPlanToReadIt() {
        when(entryRepository.findUserIdsByEditionIdAndStatusIn(
                EDITION_ID, EnumSet.of(ReadingStatus.READING, ReadingStatus.PLAN_TO_READ)))
                .thenReturn(List.of(USER_ID));

        assertThat(service.readerIdsAwaitingChapters(EDITION_ID)).containsExactly(USER_ID);
    }

    @Test
    void aReaderFollowsANovelOfTheirLibraryThroughTheEditionOfTheirEntry() {
        when(entryRepository.findByUserIdAndNovelId(USER_ID, NOVEL.id())).thenReturn(Optional.of(
                new LibraryEntryEntity(USER_ID, NOVEL.id(), EDITION_ID, ReadingStatus.READING)));

        assertThat(service.editionOf(USER_ID, NOVEL.id())).contains(EDITION_ID);
        assertThat(service.editionOf(USER_ID, NOVEL.id() + 1)).isEmpty();
    }

    @Test
    void addsANovelAsPlannedThroughItsFirstEditionWhenNoStatusIsGiven() {
        signedIn();
        when(editions.defaultEditionOf(NOVEL.id())).thenReturn(EDITION_ID);
        ArgumentCaptor<LibraryEntryEntity> saved = ArgumentCaptor.forClass(LibraryEntryEntity.class);
        when(entryRepository.save(saved.capture())).thenAnswer(call -> call.getArgument(0));

        LibraryEntryService.EntryAddition addition =
                service.add(EMAIL, new AddLibraryEntryRequest(NOVEL.id(), null, null));

        assertThat(addition.created()).isTrue();
        assertThat(addition.entry().status()).isEqualTo(ReadingStatus.PLAN_TO_READ);
        assertThat(addition.entry().novel()).isEqualTo(NOVEL);
        assertThat(saved.getValue().getEditionId()).isEqualTo(EDITION_ID);
    }

    @Test
    void addsANovelThroughTheEditionTheMemberReads() {
        signedIn();
        long readEdition = 12L;
        when(editions.requireEditionOf(NOVEL.id(), readEdition)).thenReturn(readEdition);
        ArgumentCaptor<LibraryEntryEntity> saved = ArgumentCaptor.forClass(LibraryEntryEntity.class);
        when(entryRepository.save(saved.capture())).thenAnswer(call -> call.getArgument(0));

        service.add(EMAIL, new AddLibraryEntryRequest(NOVEL.id(), null, readEdition));

        assertThat(saved.getValue().getEditionId()).isEqualTo(readEdition);
        verify(editions, never()).defaultEditionOf(anyLong());
    }

    @Test
    void refusesAnEditionOfAnotherNovel() {
        signedIn();
        when(editions.requireEditionOf(NOVEL.id(), 99L)).thenThrow(new EditionNotFoundException());

        assertThatThrownBy(() -> service.add(EMAIL, new AddLibraryEntryRequest(NOVEL.id(), null, 99L)))
                .isInstanceOf(EditionNotFoundException.class);
        verify(entryRepository, never()).save(any());
    }

    @Test
    void answersTheEntryOfANovelInTheLibraryAlreadyWithItsOwnStatus() {
        signedIn();
        when(entryRepository.findByUserIdAndNovelId(USER_ID, NOVEL.id()))
                .thenReturn(Optional.of(new LibraryEntryEntity(USER_ID, NOVEL.id(), EDITION_ID, ReadingStatus.COMPLETED)));

        LibraryEntryService.EntryAddition addition =
                service.add(EMAIL, new AddLibraryEntryRequest(NOVEL.id(), ReadingStatus.READING, null));

        assertThat(addition.created()).isFalse();
        assertThat(addition.entry().status()).isEqualTo(ReadingStatus.COMPLETED);
        verify(entryRepository, never()).save(any());
    }

    @Test
    void takesTheRemovedNovelOutOfEveryCategoryOfTheReader() {
        signedIn();
        LibraryEntryEntity entry = new LibraryEntryEntity(USER_ID, NOVEL.id(), EDITION_ID, ReadingStatus.READING);
        when(entryRepository.findByUserIdAndNovelId(USER_ID, NOVEL.id())).thenReturn(Optional.of(entry));

        service.remove(EMAIL, NOVEL.id());

        verify(categoryService).removeNovelFromAllCategories(USER_ID, NOVEL.id());
        verify(entryRepository).delete(entry);
    }

    @Test
    void refusesToRemoveANovelTheReaderDoesNotFollow() {
        signedIn();
        when(entryRepository.findByUserIdAndNovelId(USER_ID, NOVEL.id())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(EMAIL, NOVEL.id()))
                .isInstanceOf(LibraryEntryNotFoundException.class)
                .extracting(exception -> ((LibraryEntryNotFoundException) exception).code().name())
                .isEqualTo("LIBRARY_ENTRY_NOT_FOUND");
        verify(categoryService, never()).removeNovelFromAllCategories(anyLong(), anyLong());
    }

    @Test
    void theEditionsOfALibraryAmongNoneAreNoneWithoutAQuery() {
        when(entryRepository.findEditionIdsOfUserAmong(USER_ID, List.of(EDITION_ID, 99L)))
                .thenReturn(List.of(EDITION_ID));

        assertThat(service.editionIdsInLibraryAmong(USER_ID, List.of(EDITION_ID, 99L))).containsExactly(EDITION_ID);
        assertThat(service.editionIdsInLibraryAmong(USER_ID, List.of())).isEmpty();
        verify(entryRepository, times(1)).findEditionIdsOfUserAmong(anyLong(), anyCollection());
    }

    @Test
    void countsTheNovelsAReaderFollows() {
        when(entryRepository.countByUserId(USER_ID)).thenReturn(4L);

        assertThat(service.countFollowedNovels(USER_ID)).isEqualTo(4L);
    }

    private void signedIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(USER_ID);
        when(novelCatalog.requireNovel(NOVEL.id())).thenReturn(NOVEL);
    }
}
