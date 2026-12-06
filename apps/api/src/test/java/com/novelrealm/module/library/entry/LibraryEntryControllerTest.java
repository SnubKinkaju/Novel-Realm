package com.novelrealm.module.library.entry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;

@WebMvcTest(controllers = LibraryEntryController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "com\\.novelrealm\\.(module\\.account|platform\\.security)\\..*"))
@WithMockUser(LibraryEntryControllerTest.EMAIL)
class LibraryEntryControllerTest {

    static final String EMAIL = "reader@example.com";

    private static final LibraryEntryResponse ENTRY = new LibraryEntryResponse(
            new NovelResponse(7L, "Title", "Author", "Description", "cover.png", NovelStatus.ONGOING, Instant.EPOCH),
            ReadingStatus.READING,
            Instant.parse("2026-01-02T03:04:05Z"));

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private LibraryEntryService libraryEntryService;

    @Test
    void listsTheLibraryWithTheNovelNested() {
        when(libraryEntryService.listForUser(EMAIL)).thenReturn(List.of(ENTRY));

        assertThat(mvc.get().uri("/api/library"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        [{
                          "novel": {"id": 7, "coverImageUrl": "cover.png"},
                          "status": "READING",
                          "addedAt": "2026-01-02T03:04:05Z"
                        }]
                        """);
    }

    @Test
    void addsANovelWithCreated() {
        when(libraryEntryService.add(EMAIL, new AddLibraryEntryRequest(7L, ReadingStatus.READING)))
                .thenReturn(new LibraryEntryService.EntryAddition(ENTRY, true));

        assertThat(mvc.post().uri("/api/library").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"novelId\":7,\"status\":\"READING\"}"))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson().extractingPath("$.status").isEqualTo("READING");
    }

    @Test
    void answersTheEntryWithOkForANovelAlreadyFollowed() {
        when(libraryEntryService.add(any(), any())).thenReturn(new LibraryEntryService.EntryAddition(ENTRY, false));

        assertThat(mvc.post().uri("/api/library").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"novelId\":7}"))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isLenientlyEqualTo("""
                        {"novel": {"id": 7}, "status": "READING", "addedAt": "2026-01-02T03:04:05Z"}
                        """);
    }

    @Test
    void changesTheStatusOfAFollowedNovel() {
        when(libraryEntryService.updateStatus(EMAIL, 7L, ReadingStatus.READING)).thenReturn(ENTRY);

        assertThat(mvc.patch().uri("/api/library/7").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"READING\"}"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.status").isEqualTo("READING");
    }

    @Test
    void rejectsAStatusChangeWithoutAStatus() {
        assertThat(mvc.patch().uri("/api/library/7").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verify(libraryEntryService, never()).updateStatus(any(), any(), any());
    }

    @Test
    void answersNotFoundWhenRemovingANovelNotFollowed() {
        doThrow(new LibraryEntryNotFoundException(7L)).when(libraryEntryService).remove(EMAIL, 7L);

        assertThat(mvc.delete().uri("/api/library/7").with(csrf()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.message").isEqualTo("Ce roman (id 7) n'est pas dans votre bibliothèque");
    }

    @Test
    void removesANovelWithNoContent() {
        assertThat(mvc.delete().uri("/api/library/8").with(csrf())).hasStatus(HttpStatus.NO_CONTENT);

        verify(libraryEntryService).remove(EMAIL, 8L);
    }
}
