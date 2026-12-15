package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

/**
 * The golden vectors of the passage anchors, {@code anchor-vectors.json}, which the app's tests read from their own copy
 * so that the phone splits and hashes a chapter bit for bit as the server does. The values were produced by these Java
 * functions; a change of the split or of the hash fails here before it orphans every anchor stored with the old one.
 */
class ChapterCatalogServiceAnchorVectorsTest {

    private static final String VECTORS_FILE = "/anchor-vectors.json";

    private static final AnchorVectors VECTORS = readVectors();

    @Test
    void splitsEveryChapterIntoItsBlocks() {
        assertThat(VECTORS.chapters()).isNotEmpty().allSatisfy(chapter -> assertThat(
                ChapterCatalogService.splitBlocks(chapter.content())).as(chapter.name()).isEqualTo(chapter.blocks()));
    }

    @Test
    void hashesEveryBlockOfEveryChapter() {
        assertThat(VECTORS.chapters()).allSatisfy(chapter -> assertThat(
                chapter.blocks().stream().map(ChapterCatalogService::hashBlock).toList())
                .as(chapter.name()).isEqualTo(chapter.hashes()));
    }

    @Test
    void hashesEveryRangeAsTheHashOfItsBlockHashesJoined() {
        List<ChapterVector> withRanges = VECTORS.chapters().stream().filter(chapter -> !chapter.ranges().isEmpty())
                .toList();

        assertThat(withRanges).isNotEmpty().allSatisfy(chapter -> assertThat(chapter.ranges()).allSatisfy(
                range -> assertThat(rangeHash(chapter.hashes().subList(range.first(), range.last() + 1)))
                        .as("%s %d-%d", chapter.name(), range.first(), range.last()).isEqualTo(range.hash())));
    }

    @Test
    void hashesEveryTextBlindToItsAsciiSpacingOnly() {
        assertThat(VECTORS.texts()).isNotEmpty().allSatisfy(text -> assertThat(
                ChapterCatalogService.hashBlock(text.text())).as(text.name()).isEqualTo(text.hash()));
    }

    /** {@code PassageAnchorService.rangeHash}, of a module the catalog does not read: the block hashes, end to end. */
    private static String rangeHash(List<String> blockHashes) {
        return ChapterCatalogService.hashBlock(String.join("", blockHashes));
    }

    private static AnchorVectors readVectors() {
        try (InputStream file = Objects.requireNonNull(
                ChapterCatalogServiceAnchorVectorsTest.class.getResourceAsStream(VECTORS_FILE), VECTORS_FILE)) {
            return JsonMapper.shared().readValue(file, AnchorVectors.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record AnchorVectors(String about, List<ChapterVector> chapters, List<TextVector> texts) {
    }

    record ChapterVector(String name, String content, List<String> blocks, List<String> hashes,
            List<RangeVector> ranges) {
    }

    record RangeVector(int first, int last, String hash) {
    }

    record TextVector(String name, String text, String hash) {
    }
}
