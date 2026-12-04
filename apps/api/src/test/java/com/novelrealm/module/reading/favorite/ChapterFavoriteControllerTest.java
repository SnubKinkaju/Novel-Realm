package com.novelrealm.module.reading.favorite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(controllers = ChapterFavoriteController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "com\\.novelrealm\\.(module\\.account|platform\\.security)\\..*"))
@WithMockUser(ChapterFavoriteControllerTest.EMAIL)
class ChapterFavoriteControllerTest {

    static final String EMAIL = "reader@example.com";

    private static final ChapterFavoriteResponse FAVORITE =
            new ChapterFavoriteResponse(21L, 7L, 4, "The Fourth", Instant.parse("2026-01-02T03:04:05Z"));
    private static final String FAVORITE_JSON = """
            {"chapterId": 21, "novelId": 7, "chapterNumber": 4, "title": "The Fourth",
             "favoritedAt": "2026-01-02T03:04:05Z"}""";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private ChapterFavoriteService favoriteService;

    @Test
    void listsEveryFavoriteOfTheReader() {
        when(favoriteService.listForUser(EMAIL)).thenReturn(List.of(FAVORITE));

        assertThat(mvc.get().uri("/api/favorites/chapters"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("[" + FAVORITE_JSON + "]");
    }

    @Test
    void listsTheFavoritesOfOneNovel() {
        when(favoriteService.listForNovel(EMAIL, 7L)).thenReturn(List.of(FAVORITE));

        assertThat(mvc.get().uri("/api/favorites/novels/7"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.length()").isEqualTo(1);
    }

    @Test
    void addsAFavoriteWithCreated() {
        when(favoriteService.add(EMAIL, 21L)).thenReturn(FAVORITE);

        assertThat(mvc.post().uri("/api/favorites/chapters/21").with(csrf()))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson().isStrictlyEqualTo(FAVORITE_JSON);
    }

    @Test
    void answersConflictForAChapterAlreadyFavorited() {
        when(favoriteService.add(EMAIL, 21L)).thenThrow(new ChapterAlreadyFavoritedException(21L));

        assertThat(mvc.post().uri("/api/favorites/chapters/21").with(csrf()))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().isLenientlyEqualTo("""
                        {"status": 409, "message": "Ce chapitre (id 21) est déjà dans vos favoris"}""");
    }

    @Test
    void removesAFavoriteWithNoContent() {
        assertThat(mvc.delete().uri("/api/favorites/chapters/21").with(csrf())).hasStatus(HttpStatus.NO_CONTENT);

        verify(favoriteService).remove(EMAIL, 21L);
    }

    @Test
    void answersNotFoundWhenRemovingAChapterNotFavorited() {
        doThrow(new ChapterFavoriteNotFoundException(21L)).when(favoriteService).remove(EMAIL, 21L);

        assertThat(mvc.delete().uri("/api/favorites/chapters/21").with(csrf()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().isLenientlyEqualTo("""
                        {"status": 404, "message": "Ce chapitre (id 21) n'est pas dans vos favoris"}""");
    }
}
