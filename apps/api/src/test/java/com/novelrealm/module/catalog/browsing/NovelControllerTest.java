package com.novelrealm.module.catalog.browsing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.filter.OncePerRequestFilter;

import com.novelrealm.module.catalog.genre.GenreResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelDetailResponse;
import com.novelrealm.module.catalog.novel.NovelNotFoundException;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;

@WebMvcTest(controllers = NovelController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = OncePerRequestFilter.class))
class NovelControllerTest {

    private static final Instant CREATED_AT = Instant.parse("2026-11-02T08:00:00Z");

    private static final int MULTIPLE_CHOICES = 300;

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private NovelSearchService novelSearchService;

    @MockitoBean
    private NovelCatalogService novelCatalogService;

    @Test
    @WithMockUser
    void searchesWithTheQueryParametersAndAnswersAPage() {
        NovelResponse novel = new NovelResponse(1L, "Saga", "Author", "Text", null, NovelStatus.ONGOING, CREATED_AT);
        when(novelSearchService.search(any())).thenReturn(new PageImpl<>(List.of(novel), PageRequest.of(2, 5), 11));

        assertThat(mvc.get().uri("/api/novels").param("q", "saga").param("genreId", "4").param("status", "COMPLETED")
                        .param("sort", "rating").param("page", "2").param("size", "5"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        {"content": [{"title": "Saga", "status": "ONGOING"}],
                         "page": 2, "size": 5, "totalElements": 11, "totalPages": 3}""");

        verify(novelSearchService).search(new NovelSearchRequest("saga", 4L, NovelStatus.COMPLETED, "rating", 2, 5));
    }

    @Test
    @WithMockUser
    void searchesWithoutParameters() {
        when(novelSearchService.search(any())).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        assertThat(mvc.get().uri("/api/novels"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"content\": []}");

        verify(novelSearchService).search(new NovelSearchRequest(null, null, null, null, null, null));
    }

    @Test
    @WithMockUser
    void showsANovelWithItsGenresAndRating() {
        when(novelCatalogService.detail(1L)).thenReturn(new NovelDetailResponse(1L, "Saga", "Author", "Text", null,
                NovelStatus.COMPLETED, CREATED_AT, List.of(new GenreResponse(2L, "Action")), 4.5, 2));

        assertThat(mvc.get().uri("/api/novels/1"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        {"genres": [{"id": 2, "name": "Action"}], "averageRating": 4.5, "ratingCount": 2}""");
    }

    @Test
    @WithMockUser
    void answers404ForAnUnknownNovel() {
        when(novelCatalogService.detail(9L)).thenThrow(new NovelNotFoundException(9L));

        assertThat(mvc.get().uri("/api/novels/9"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().isLenientlyEqualTo("{\"status\": 404, \"message\": \"Aucun novel trouvé avec l'id 9\"}");
    }

    /** The security configuration of the account module answers 401; this slice only proves the call is refused. */
    @Test
    void refusesAnAnonymousReader() {
        assertThat(mvc.get().uri("/api/novels")).satisfies(result ->
                assertThat(result.getResponse().getStatus()).isGreaterThanOrEqualTo(MULTIPLE_CHOICES));

        verifyNoInteractions(novelSearchService);
    }
}
