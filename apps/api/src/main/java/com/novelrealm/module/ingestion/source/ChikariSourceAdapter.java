package com.novelrealm.module.ingestion.source;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * chikari.moe through its public JSON API {@code /api/novels/*}, the text novels; its {@code /api/series/*}, which
 * serve images, are not used. The JSON is read field by field from a {@link JsonNode}, which tolerates unknown fields
 * and saves a second set of records for the wire: a missing or malformed value is absent, never an error. See
 * docs/features/ingestion.md for the endpoints.
 */
@Component
class ChikariSourceAdapter implements SourcePort {

    private static final String SOURCE_KEY = "chikari";
    private static final String UNKNOWN_AUTHOR = "Inconnu";
    private static final String AUTHOR_ROLE = "author";

    private static final String CATALOG = "/api/series";
    private static final String NOVEL = "/api/novels/{slug}";
    private static final String CHAPTERS = "/api/novels/{slug}/chapters";
    private static final String CHAPTER_TEXT = "/api/novels/{slug}/chapters/{number}/read";
    private static final String NOVEL_PAGE = "/novels/";

    private static final String OFFSET = "offset";
    private static final String LIMIT = "limit";
    private static final String SORT = "sort";
    private static final String TYPE = "type";
    private static final String NOVEL_TYPE = "novel";
    private static final String ITEMS = "items";
    private static final String TOTAL = "total";
    private static final String TITLE = "title";
    private static final String NUMBER = "number";
    private static final String NAME = "name";
    private static final String ID = "id";
    private static final String SLUG = "slug";
    private static final String COVER_URL = "cover_url";
    private static final String STATUS = "status";
    private static final String NSFW = "is_nsfw";
    private static final String CHAPTER_COUNT = "chapter_count";
    private static final String LAST_CHAPTER_AT = "last_chapter_at";

    private final ChikariClient client;

    ChikariSourceAdapter(ChikariClient client) {
        this.client = client;
    }

    @Override
    public String sourceKey() {
        return SOURCE_KEY;
    }

    @Override
    public SourcePageResponse<SourceNovelResponse> listCatalog(String sort, int offset, int limit) {
        JsonNode root = client.get(uri -> {
            uri.path(CATALOG).queryParam(TYPE, NOVEL_TYPE).queryParam(OFFSET, offset).queryParam(LIMIT, limit);

            if (sort != null && !sort.isBlank()) {
                uri.queryParam(SORT, sort.strip());
            }

            return uri.build();
        }, "catalog (offset=" + offset + ")");

        List<SourceNovelResponse> items = new ArrayList<>();
        root.path(ITEMS).forEach(card -> items.add(catalogCard(card)));
        return page(root, items, offset, limit);
    }

    @Override
    public SourceNovelResponse fetchNovel(String slug) {
        JsonNode novel = client.get(uri -> uri.path(NOVEL).build(slug), "detail of novel '" + slug + "'");

        return new SourceNovelResponse(
                novel.path(ID).asLong(0),
                novel.path(SLUG).asString(slug),
                novel.path(TITLE).asString(""),
                pickAuthor(novel.path("authors")),
                novel.path("description").asString(""),
                blankToNull(novel.path(COVER_URL).asString("")),
                novel.path(STATUS).asString(""),
                novel.path(NSFW).asBoolean(false),
                novel.path(CHAPTER_COUNT).asInt(0),
                decimal(novel.path("latest_number")).orElse(null),
                instantOrNull(novel.path(LAST_CHAPTER_AT).asString("")),
                genreNames(novel.path("genres")));
    }

    /** The chapters of a page; an entry without a number cannot be fetched, and is left out. */
    @Override
    public SourcePageResponse<SourceChapterEntryResponse> listChapters(String slug, int offset, int limit) {
        JsonNode root = client.get(uri -> uri.path(CHAPTERS).queryParam(OFFSET, offset).queryParam(LIMIT, limit)
                .build(slug), "chapters of '" + slug + "' (offset=" + offset + ")");

        List<SourceChapterEntryResponse> items = new ArrayList<>();

        for (JsonNode chapter : root.path(ITEMS)) {
            decimal(chapter.path(NUMBER)).ifPresent(
                    number -> items.add(new SourceChapterEntryResponse(number, chapter.path(TITLE).asString(""))));
        }

        return page(root, items, offset, limit);
    }

    /** The number travels in the path without trailing zeros, {@code 12} rather than {@code 12.00}, as the reader. */
    @Override
    public SourceChapterResponse fetchChapter(String slug, BigDecimal number) {
        String plainNumber = plain(number);
        JsonNode chapter = client.get(uri -> uri.path(CHAPTER_TEXT).build(slug, plainNumber),
                "text of chapter " + plainNumber + " of '" + slug + "'");

        return new SourceChapterResponse(
                decimal(chapter.path(NUMBER)).orElse(number),
                chapter.path(TITLE).asString(""),
                chapter.path("body").asString(""),
                chapter.path("locked").asBoolean(false));
    }

    /** The page of the novel on the site, {@code /novels/saga}, as the Chikari source of the app names it. */
    @Override
    public String novelAddress(String slug) {
        return NOVEL_PAGE + slug;
    }

    /** The page of the chapter, {@code /novels/saga/12}, its number as the path of its text writes it. */
    @Override
    public String chapterAddress(String slug, BigDecimal number) {
        return novelAddress(slug) + "/" + plain(number);
    }

    /**
     * The author of a novel among its {@code authors[]} and their roles: the first whose role is {@code "author"}, else
     * the first named, else {@value #UNKNOWN_AUTHOR}, since the catalogue requires one.
     */
    static String pickAuthor(JsonNode authors) {
        String firstNamed = null;

        for (JsonNode author : authors) {
            String name = author.path(NAME).asString("");

            if (name.isBlank()) {
                continue;
            }

            if (AUTHOR_ROLE.equalsIgnoreCase(author.path("role").asString(""))) {
                return name;
            }

            firstNamed = firstNamed == null ? name : firstNamed;
        }

        return firstNamed != null ? firstNamed : UNKNOWN_AUTHOR;
    }

    private static String plain(BigDecimal number) {
        return number.stripTrailingZeros().toPlainString();
    }

    static @Nullable String blankToNull(String text) {
        return text.isBlank() ? null : text;
    }

    static Optional<BigDecimal> decimal(JsonNode node) {
        String raw = node.isNull() ? "" : node.asString("");

        if (raw.isBlank()) {
            return Optional.empty();
        }

        try {
            return Optional.of(new BigDecimal(raw));
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    /** An instant in ISO 8601, with a {@code Z} or with an offset such as {@code +00:00}; null when unreadable. */
    static @Nullable Instant instantOrNull(String iso) {
        try {
            return Instant.parse(iso);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    /** A novel of the catalogue page, which carries neither author, description nor genres: the import fetches them. */
    private static SourceNovelResponse catalogCard(JsonNode card) {
        return new SourceNovelResponse(
                card.path(ID).asLong(0),
                card.path(SLUG).asString(""),
                card.path(TITLE).asString(""),
                "",
                "",
                blankToNull(card.path(COVER_URL).asString("")),
                card.path(STATUS).asString(""),
                card.path(NSFW).asBoolean(false),
                card.path(CHAPTER_COUNT).asInt(0),
                decimal(card.path("latest_chapter")).orElse(null),
                instantOrNull(card.path(LAST_CHAPTER_AT).asString("")),
                List.of());
    }

    private static <T> SourcePageResponse<T> page(JsonNode root, List<T> items, int offset, int limit) {
        return new SourcePageResponse<>(items, root.path(TOTAL).asInt(items.size()), root.path(OFFSET).asInt(offset),
                root.path(LIMIT).asInt(limit));
    }

    private static List<String> genreNames(JsonNode genres) {
        List<String> names = new ArrayList<>();

        for (JsonNode genre : genres) {
            String name = genre.path(NAME).asString("");

            if (!name.isBlank()) {
                names.add(name);
            }
        }

        return names;
    }
}
