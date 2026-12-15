package com.novelrealm.module.library.news;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;
import com.novelrealm.module.library.news.LibraryNewsRequest.HeldEditionRequest;
import com.novelrealm.module.library.news.LibraryNewsResponse.EditionNewsResponse;
import com.novelrealm.module.library.news.LibraryNewsResponse.NewChapterResponse;
import com.novelrealm.platform.security.JwtService;
import com.novelrealm.platform.security.SecurityConfig;
import com.novelrealm.platform.security.TokenService;

@WebMvcTest(LibraryNewsController.class)
@Import(SecurityConfig.class)
class LibraryNewsControllerTest {

    private static final String EMAIL = "reader@example.com";

    private static final LibraryNewsResponse NEWS = new LibraryNewsResponse(3600, List.of(new EditionNewsResponse(
            12L, 1206, new BigDecimal("1206.00"), Instant.parse("2026-12-14T09:12:00Z"), true,
            List.of(new NewChapterResponse(99_100L, 1205, new BigDecimal("1205.50"), "The return", "/novel/1205-5",
                    Instant.parse("2026-12-14T08:00:00Z"))),
            false)));

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private LibraryNewsService libraryNewsService;

    @MockitoBean
    private TokenService tokenService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private AuthenticationSuccessHandler googleSignIn;

    @Test
    void answersWhatIsNewForEachEditionOfTheLibrary() {
        when(libraryNewsService.check(EMAIL, new LibraryNewsRequest(
                List.of(new HeldEditionRequest(12L, 1204), new HeldEditionRequest(13L, null)))))
                .thenReturn(NEWS);

        assertThat(post("""
                {"editions": [{"editionId": 12, "latestChapterNumber": 1204}, {"editionId": 13}]}
                """))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        {"recheckAfterSeconds": 3600, "editions": [{
                          "editionId": 12, "chapterCount": 1206, "latestNumber": 1206.00,
                          "lastCheckedAt": "2026-12-14T09:12:00Z", "recentlyChecked": true, "truncated": false,
                          "newChapters": [{"id": 99100, "chapterNumber": 1205, "sourceNumber": 1205.50,
                                           "title": "The return", "address": "/novel/1205-5",
                                           "publishedAt": "2026-12-14T08:00:00Z"}]
                        }]}
                        """);
    }

    @Test
    void refusesMoreThanFiveHundredEditionsAndAnEditionWithoutItsId() {
        String edition = "{\"editionId\": 1}";
        String editions = String.join(",", Collections.nCopies(LibraryNewsRequest.MAX_EDITIONS + 1, edition));

        assertThat(post("{\"editions\": [" + editions + "]}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("{\"editions\": [{\"latestChapterNumber\": 3}]}")).hasStatus(HttpStatus.BAD_REQUEST);
        verify(libraryNewsService, never()).check(any(), any());
    }

    @Test
    void answersTheNovelsOfTheLibraryWithTheEditionEachIsFollowedThrough() {
        when(libraryNewsService.editions(EMAIL)).thenReturn(List.of(new LibraryEditionResponse(7L, "Saga",
                NovelStatus.ONGOING, List.of(4L), 12, 5, null,
                new EditionResponse(21L, 7L, "romans", "/saga", "fr", null, null))));

        assertThat(mvc.get().uri("/api/library/news/editions").with(user(EMAIL)))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        [{"novelId": 7, "title": "Saga", "status": "ONGOING", "categoryIds": [4], "totalChapters": 12,
                          "readChapters": 5, "latestChapterNumber": null,
                          "edition": {"id": 21, "novelId": 7, "source": "romans", "address": "/saga", "language": "fr"}}]
                        """);
    }

    @Test
    void anAnonymousReadOfTheEditionsIsUnauthorized() {
        assertThat(mvc.get().uri("/api/library/news/editions")).hasStatus(HttpStatus.UNAUTHORIZED);

        verifyNoInteractions(libraryNewsService);
    }

    @Test
    void anAnonymousCallIsUnauthorized() {
        assertThat(mvc.post().uri("/api/library/news").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"editions\": []}"))
                .hasStatus(HttpStatus.UNAUTHORIZED);

        verifyNoInteractions(libraryNewsService);
    }

    private MockMvcTester.MockMvcRequestBuilder post(String body) {
        return mvc.post().uri("/api/library/news").with(user(EMAIL)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
