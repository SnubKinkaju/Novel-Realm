package com.novelrealm.module.ingestion.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.util.DefaultUriBuilderFactory;
import org.springframework.web.util.UriBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ChikariSourceAdapterTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Instant LAST_CHAPTER_AT = Instant.parse("2026-11-02T08:00:00Z");

    @Mock
    private ChikariClient client;

    @Test
    void readsTheDetailOfANovel() {
        when(client.get(any(), anyString())).thenReturn(json("""
                {"id": 42, "slug": "saga", "title": "Saga", "description": "Text", "cover_url": " ",
                 "status": "completed", "is_nsfw": true, "chapter_count": 12, "latest_number": "12.5",
                 "last_chapter_at": "2026-11-02T08:00:00Z",
                 "authors": [{"name": "Writer", "role": "author"}],
                 "genres": [{"name": "Fantasy"}, {"name": ""}]}
                """));

        SourceNovelResponse novel = adapter().fetchNovel("saga");

        assertThat(novel).isEqualTo(new SourceNovelResponse(42, "saga", "Saga", "Writer", "Text", null, "completed",
                true, 12, new BigDecimal("12.5"), LAST_CHAPTER_AT, List.of("Fantasy")));
    }

    @Test
    void namesThePagesOfANovelAndOfItsChaptersAsTheChikariSourceOfTheAppDoes() {
        ChikariSourceAdapter adapter = adapter();

        assertThat(adapter.novelAddress("saga")).isEqualTo("/novels/saga");
        assertThat(adapter.chapterAddress("saga", new BigDecimal("12.00"))).isEqualTo("/novels/saga/12");
        assertThat(adapter.chapterAddress("saga", new BigDecimal("100"))).isEqualTo("/novels/saga/100");
        assertThat(adapter.chapterAddress("saga", new BigDecimal("2.50"))).isEqualTo("/novels/saga/2.5");
    }

    @Test
    void readsACatalogPageAndCountsItsItemsWithoutATotal() {
        when(client.get(any(), anyString())).thenReturn(json("""
                {"items": [{"id": 1, "slug": "saga", "title": "Saga", "latest_chapter": 3}], "offset": 0, "limit": 24}
                """));

        SourcePageResponse<SourceNovelResponse> page = adapter().listCatalog("added", 0, 24);

        assertThat(page.total()).isEqualTo(1);
        assertThat(page.items()).singleElement().satisfies(card -> {
            assertThat(card.slug()).isEqualTo("saga");
            assertThat(card.author()).isEmpty();
            assertThat(card.latestNumber()).isEqualByComparingTo("3");
        });
    }

    @Test
    void asksTheCatalogForTheNovelsOnly() {
        ArgumentCaptor<Function<UriBuilder, URI>> uri = ArgumentCaptor.captor();
        when(client.get(uri.capture(), anyString())).thenReturn(json("""
                {"items": [], "total": 0}
                """));

        adapter().listCatalog("added", 48, 24);

        URI asked = uri.getValue().apply(new DefaultUriBuilderFactory("https://source.test").builder());
        assertThat(asked.getPath()).isEqualTo("/api/series");
        assertThat(asked.getQuery()).isEqualTo("type=novel&offset=48&limit=24&sort=added");
    }

    @Test
    void leavesOutTheChaptersWithoutNumber() {
        when(client.get(any(), anyString())).thenReturn(json("""
                {"items": [{"number": "1", "title": "One"}, {"title": "No number"}, {"number": 1.5}], "total": 3}
                """));

        SourcePageResponse<SourceChapterEntryResponse> page = adapter().listChapters("saga", 0, 100);

        assertThat(page.items()).extracting(SourceChapterEntryResponse::title).containsExactly("One", "");
        assertThat(page.total()).isEqualTo(3);
    }

    @Test
    void keepsTheNumberAskedForWhenTheChapterGivesNone() {
        when(client.get(any(), anyString())).thenReturn(json("""
                {"title": "Seven", "body": "", "locked": true}
                """));

        SourceChapterResponse chapter = adapter().fetchChapter("saga", new BigDecimal("7.00"));

        assertThat(chapter.number()).isEqualByComparingTo("7");
        assertThat(chapter.isEmptyOrLocked()).isTrue();
    }

    @Test
    void picksTheAuthorByRoleElseTheFirstNamedElseUnknown() {
        assertThat(ChikariSourceAdapter.pickAuthor(json("""
                [{"name": "Translator", "role": "translator"}, {"name": "Writer", "role": "Author"}]
                """))).isEqualTo("Writer");
        assertThat(ChikariSourceAdapter.pickAuthor(json("""
                [{"name": " ", "role": "author"}, {"name": "Artist", "role": "artist"}]
                """))).isEqualTo("Artist");
        assertThat(ChikariSourceAdapter.pickAuthor(json("[]"))).isEqualTo("Inconnu");
    }

    @Test
    void readsADecimalFromANumberOrAStringAndNothingElse() {
        assertThat(ChikariSourceAdapter.decimal(json("12.5"))).hasValueSatisfying(
                number -> assertThat(number).isEqualByComparingTo("12.5"));
        assertThat(ChikariSourceAdapter.decimal(json("\"7\""))).hasValueSatisfying(
                number -> assertThat(number).isEqualByComparingTo("7"));
        assertThat(ChikariSourceAdapter.decimal(json("\"seven\""))).isEmpty();
        assertThat(ChikariSourceAdapter.decimal(json("null"))).isEmpty();
        assertThat(ChikariSourceAdapter.decimal(json("{}").path("missing"))).isEmpty();
    }

    @Test
    void readsAnInstantWithAZoneOrAnOffset() {
        assertThat(ChikariSourceAdapter.instantOrNull("2026-11-02T08:00:00Z")).isEqualTo(LAST_CHAPTER_AT);
        assertThat(ChikariSourceAdapter.instantOrNull("2026-11-02T10:00:00+02:00")).isEqualTo(LAST_CHAPTER_AT);
        assertThat(ChikariSourceAdapter.instantOrNull("yesterday")).isNull();
        assertThat(ChikariSourceAdapter.instantOrNull("")).isNull();
    }

    @Test
    void turnsABlankTextIntoNothing() {
        assertThat(ChikariSourceAdapter.blankToNull("  ")).isNull();
        assertThat(ChikariSourceAdapter.blankToNull("https://cover")).isEqualTo("https://cover");
    }

    private ChikariSourceAdapter adapter() {
        return new ChikariSourceAdapter(client);
    }

    private static JsonNode json(String text) {
        return JSON.readTree(text);
    }
}
