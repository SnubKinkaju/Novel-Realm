package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService.BlockResolution;

class ChapterCatalogServiceBlocksTest {

    @Test
    void splitsTheNonBlankLinesStripped() {
        assertThat(ChapterCatalogService.splitBlocks("  First line \n\n   \nSecond\n"))
                .containsExactly("First line", "Second");
        assertThat(ChapterCatalogService.splitBlocks(null)).isEmpty();
    }

    @Test
    void hashesBlindToSpacingWithTheStoredLength() {
        String hash = ChapterCatalogService.hashBlock("The  dragon\twakes");

        assertThat(hash).hasSize(ChapterCatalogService.BLOCK_HASH_LENGTH)
                .isEqualTo(ChapterCatalogService.hashBlock(" The dragon wakes "));
        assertThat(hash).isNotEqualTo(ChapterCatalogService.hashBlock("The dragon sleeps"));
    }

    @Test
    void findsTheBlockAtItsStoredIndex() {
        List<String> blocks = blocks(10);

        assertThat(ChapterCatalogService.resolveBlock(blocks, 4, ChapterCatalogService.hashBlock("Block 4")))
                .isEqualTo(new BlockResolution(true, 4));
    }

    @Test
    void findsAMovedBlockAmongItsNeighboursThenAnywhere() {
        List<String> blocks = blocks(20);

        assertThat(ChapterCatalogService.resolveBlock(blocks, 7, ChapterCatalogService.hashBlock("Block 4"))
                .blockIndex()).isEqualTo(4);
        assertThat(ChapterCatalogService.resolveBlock(blocks, 0, ChapterCatalogService.hashBlock("Block 18"))
                .blockIndex()).isEqualTo(18);
    }

    @Test
    void declaresTheAnchorDeadWhenItsBlockIsGone() {
        List<String> blocks = blocks(3);

        assertThat(ChapterCatalogService.resolveBlock(blocks, 1, ChapterCatalogService.hashBlock("Removed")))
                .isEqualTo(BlockResolution.dead());
        assertThat(ChapterCatalogService.resolveBlock(blocks, 1, null).alive()).isFalse();
        assertThat(ChapterCatalogService.resolveBlock(List.of(), 0, ChapterCatalogService.hashBlock("Block 0"))
                .alive()).isFalse();
    }

    private static List<String> blocks(int count) {
        return IntStream.range(0, count).mapToObj(index -> "Block " + index).toList();
    }
}
