package com.novelrealm.module.passage.quote;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.QuoteSpan;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.platform.web.ApiException;

/**
 * What a selection must be to become a quote: blocks of the chapter, offsets that select something without cutting a
 * character in two, and a text within the limit of a quote, the same whether the server cuts it or the app sends it.
 */
final class QuoteSelectionValidator {

    private static final String PARAGRAPH_BREAK = "\n\n";

    private QuoteSelectionValidator() {
    }

    /**
     * Requires the text the app sent, when it sent one, to hold something and only characters a quote can show: the
     * line breaks between its paragraphs and tabulations are the only control characters it keeps.
     *
     * @throws ApiException {@code QUOTE_TEXT_INVALID} otherwise
     */
    static void requireQuotable(@Nullable String text) {
        if (text != null && (text.isBlank() || text.codePoints().anyMatch(QuoteSelectionValidator::isForbidden))) {
            throw new ApiException(PassageErrorKind.QUOTE_TEXT_INVALID);
        }
    }

    /**
     * The quote of a selection as the app sent it, on a chapter the server holds no text of: the text the app selected
     * and, for a selection over several blocks, the hash of its range.
     *
     * @throws ApiException when the selection runs backwards or selects nothing, its text holds a character a quote
     *         cannot show, or a selection over several blocks comes without the hash of its range
     */
    static Quotation sentQuotation(CreateQuoteRequest request) {
        int first = request.blockIndex();
        int last = request.lastBlockIndex();
        @Nullable String selected = request.text();
        String text = selected == null ? "" : selected.strip();

        if (last < first) {
            throw new ApiException(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
        }

        if (text.isEmpty() || (first == last && request.endOffset() <= request.startOffset())) {
            throw new ApiException(PassageErrorKind.SELECTION_EMPTY);
        }

        requireQuotable(text);

        return new Quotation(request.startOffset(), request.endOffset(), text, sentSpan(request, last));
    }

    private static @Nullable QuoteSpan sentSpan(CreateQuoteRequest request, int last) {
        if (last == request.blockIndex()) {
            return null;
        }

        String rangeHash = request.rangeHash();

        if (rangeHash == null) {
            throw new ApiException(PassageErrorKind.ANCHOR_INVALID);
        }

        return new QuoteSpan(last, rangeHash);
    }

    static List<String> blockHashes(List<String> blocks) {
        return blocks.stream().map(ChapterCatalogService::hashBlock).toList();
    }

    private static boolean isForbidden(int codePoint) {
        return Character.getType(codePoint) == Character.CONTROL && codePoint != '\n' && codePoint != '\t';
    }

    /** A selection from {@code start} in block {@code first} to {@code end}, excluded, in block {@code last}. */
    record QuoteRange(int first, int start, int last, int end) {

        /**
         * The selection the request names, without the empty ends of a selection over several blocks.
         *
         * @throws ApiException when its blocks are not in the chapter, or it is empty or cuts a character
         */
        static QuoteRange from(List<String> blocks, CreateQuoteRequest request) {
            int first = request.blockIndex();
            int last = request.lastBlockIndex();

            if (first < 0 || last < first || last >= blocks.size()) {
                throw new ApiException(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
            }

            QuoteRange range = normalize(blocks, request, last);
            range.validateOffsets(blocks);

            return range;
        }

        private static QuoteRange normalize(List<String> blocks, CreateQuoteRequest request, int last) {
            int first = request.blockIndex();
            int start = Math.clamp(request.startOffset(), 0, blocks.get(first).length());
            int end = Math.clamp(request.endOffset(), 0, blocks.get(last).length());

            if (first < last && start == blocks.get(first).length()) {
                first++;
                start = 0;
            }

            if (first < last && end == 0) {
                last--;
                end = blocks.get(last).length();
            }

            return new QuoteRange(first, start, last, end);
        }

        private void validateOffsets(List<String> blocks) {
            if (first == last && end <= start) {
                throw new ApiException(PassageErrorKind.SELECTION_EMPTY);
            }

            if (splitsCharacter(blocks.get(first), start) || splitsCharacter(blocks.get(last), end)) {
                throw new ApiException(PassageErrorKind.SELECTION_SPLITS_CHARACTER);
            }
        }

        /**
         * The text of the selection, its paragraphs apart, frozen with the hash of its range when it covers several.
         *
         * @throws ApiException when it is empty or longer than a quote
         */
        Quotation capture(List<String> blocks) {
            StringBuilder excerpt = new StringBuilder();

            for (int index = first; index <= last; index++) {
                if (index > first) {
                    excerpt.append(PARAGRAPH_BREAK);
                }

                excerpt.append(selectedPart(blocks.get(index), index));

                if (excerpt.length() > PassageAnnotationEntity.MAX_QUOTED_LENGTH) {
                    throw new ApiException(PassageErrorKind.QUOTE_TOO_LONG,
                            Map.of("max", PassageAnnotationEntity.MAX_QUOTED_LENGTH));
                }
            }

            if (excerpt.isEmpty()) {
                throw new ApiException(PassageErrorKind.SELECTION_EMPTY);
            }

            List<String> hashes = blockHashes(blocks.subList(first, last + 1));
            QuoteSpan span = first == last ? null : new QuoteSpan(last, PassageAnchorService.rangeHash(hashes));

            return new Quotation(start, end, excerpt.toString(), span);
        }

        private String selectedPart(String block, int index) {
            String part = block.substring(index == first ? start : 0, index == last ? end : block.length());

            if (index == first) {
                part = part.stripLeading();
            }

            return index == last ? part.stripTrailing() : part;
        }

        private static boolean splitsCharacter(String text, int offset) {
            return offset > 0 && offset < text.length() && Character.isHighSurrogate(text.charAt(offset - 1))
                    && Character.isLowSurrogate(text.charAt(offset));
        }
    }
}
