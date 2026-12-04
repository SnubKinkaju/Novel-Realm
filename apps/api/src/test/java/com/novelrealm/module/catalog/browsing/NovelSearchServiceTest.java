package com.novelrealm.module.catalog.browsing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;

class NovelSearchServiceTest {

    private static final Page<NovelResponse> EMPTY = new PageImpl<>(List.of());

    private final NovelCatalogService catalog = mock(NovelCatalogService.class);
    private final NovelSearchService service = new NovelSearchService(catalog);

    @Test
    void sortsTheNewestFirstByDefaultAndForAnUnknownOrder() {
        when(catalog.search(any(), any(), any(), any())).thenReturn(EMPTY);

        service.search(request("shuffle", null, null));

        assertThat(searchedPage().getSort()).isEqualTo(Sort.by("createdAt").descending());
    }

    @Test
    void sortsByTitleAndPassesTheFilters() {
        when(catalog.search(any(), any(), any(), any())).thenReturn(EMPTY);

        Page<NovelResponse> page = service.search(
                new NovelSearchRequest("dragon", 4L, NovelStatus.ONGOING, "TITLE", null, null));

        assertThat(page).isSameAs(EMPTY);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(catalog).search(eq("dragon"), eq(NovelStatus.ONGOING), eq(4L), pageable.capture());
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by("title").ascending());
    }

    @Test
    void searchesByPopularityAndByRating() {
        when(catalog.searchByPopularity(any(), any(), any(), any())).thenReturn(EMPTY);
        when(catalog.searchByRating(any(), any(), any(), any())).thenReturn(EMPTY);

        service.search(request("popularity", null, null));
        service.search(request("rating", null, null));

        verify(catalog).searchByPopularity(isNull(), isNull(), isNull(), eq(PageRequest.of(0, 20)));
        verify(catalog).searchByRating(isNull(), isNull(), isNull(), eq(PageRequest.of(0, 20)));
    }

    @Test
    void boundsThePageAndItsSize() {
        when(catalog.search(any(), any(), any(), any())).thenReturn(EMPTY);

        assertThat(pageOf(request(null, null, null))).isEqualTo(PageRequest.of(0, 20));
        assertThat(pageOf(request(null, -3, 0))).isEqualTo(PageRequest.of(0, 1));
        assertThat(pageOf(request(null, 2, 500))).isEqualTo(PageRequest.of(2, 100));
    }

    private Pageable pageOf(NovelSearchRequest request) {
        service.search(request);
        Pageable searched = searchedPage();

        return PageRequest.of(searched.getPageNumber(), searched.getPageSize());
    }

    private Pageable searchedPage() {
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(catalog, atLeastOnce()).search(any(), any(), any(), pageable.capture());

        return pageable.getValue();
    }

    private static NovelSearchRequest request(String sort, Integer page, Integer size) {
        return new NovelSearchRequest(null, null, null, sort, page, size);
    }
}
