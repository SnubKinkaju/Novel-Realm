package com.novelrealm.module.catalog.browsing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.novelrealm.module.catalog.browsing.NovelSort.NovelSortDirection;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelCatalogService.SearchCriteria;
import com.novelrealm.module.catalog.novel.NovelCatalogService.SearchOrder;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;

class NovelSearchServiceTest {

    private static final Page<NovelResponse> EMPTY = new PageImpl<>(List.of());

    private final NovelCatalogService catalog = mock(NovelCatalogService.class);
    private final NovelSearchService service = new NovelSearchService(catalog);

    @BeforeEach
    void answerEmpty() {
        when(catalog.search(any(), any(), any())).thenReturn(EMPTY);
    }

    @Test
    void sortsTheNewestFirstByDefaultAndForAnUnknownOrder() {
        service.search(request("shuffle", null));
        service.search(request(null, null));

        assertThat(searched().order()).isEqualTo(new SearchOrder("recent", true));
    }

    @Test
    void sortsTheTitlesFromAToZAndTheOtherOrdersFromTheMostUnlessADirectionIsAsked() {
        assertThat(orderOf(request("TITLE", null))).isEqualTo(new SearchOrder("title", false));
        assertThat(orderOf(request("popularity", null))).isEqualTo(new SearchOrder("popularity", true));
        assertThat(orderOf(request("rating", NovelSortDirection.ASC))).isEqualTo(new SearchOrder("rating", false));
        assertThat(orderOf(request("title", NovelSortDirection.DESC))).isEqualTo(new SearchOrder("title", true));
    }

    @Test
    void requiresTheSingleAndTheListedGenresAndExcludesTheOthers() {
        Page<NovelResponse> page = service.search(new NovelSearchRequest("dragon", 4L, List.of(4L, 6L), List.of(9L),
                NovelStatus.ONGOING, null, null, null, null));

        assertThat(page).isSameAs(EMPTY);
        assertThat(searched().criteria()).isEqualTo(
                new SearchCriteria("dragon", NovelStatus.ONGOING, List.of(), List.of(4L, 4L, 6L), List.of(9L)));
    }

    @Test
    void boundsThePageAndItsSize() {
        assertThat(pageOf(paged(null, null))).isEqualTo(PageRequest.of(0, 20));
        assertThat(pageOf(paged(-3, 0))).isEqualTo(PageRequest.of(0, 1));
        assertThat(pageOf(paged(2, 500))).isEqualTo(PageRequest.of(2, 100));
    }

    private SearchOrder orderOf(NovelSearchRequest request) {
        service.search(request);

        return searched().order();
    }

    private Pageable pageOf(NovelSearchRequest request) {
        service.search(request);

        return searched().page();
    }

    private Searched searched() {
        ArgumentCaptor<SearchCriteria> criteria = ArgumentCaptor.forClass(SearchCriteria.class);
        ArgumentCaptor<SearchOrder> order = ArgumentCaptor.forClass(SearchOrder.class);
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(catalog, atLeastOnce()).search(criteria.capture(), order.capture(), page.capture());

        return new Searched(criteria.getValue(), order.getValue(), page.getValue());
    }

    private static NovelSearchRequest request(@Nullable String sort, @Nullable NovelSortDirection direction) {
        return new NovelSearchRequest(null, null, null, null, null, sort, direction, null, null);
    }

    private static NovelSearchRequest paged(@Nullable Integer page, @Nullable Integer size) {
        return new NovelSearchRequest(null, null, null, null, null, null, null, page, size);
    }

    private record Searched(SearchCriteria criteria, SearchOrder order, Pageable page) {
    }
}
