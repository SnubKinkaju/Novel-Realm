package com.novelrealm.module.passage.quote;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.QuoteSpan;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.platform.web.ApiException;

/** What a selection the app sends must be to become a quote: a range that selects something, in a quotable text. */
final class QuoteSelectionValidator {

    private QuoteSelectionValidator() {
    }

    /**
     * The quote of a selection as the app sent it: the text the app selected and, for a selection over several blocks,
     * the hash of its range.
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

    /**
     * Requires the text to hold only characters a quote can show: the line breaks between its paragraphs and
     * tabulations are the only control characters it keeps.
     *
     * @throws ApiException {@code QUOTE_TEXT_INVALID} otherwise
     */
    private static void requireQuotable(String text) {
        if (text.codePoints().anyMatch(QuoteSelectionValidator::isForbidden)) {
            throw new ApiException(PassageErrorKind.QUOTE_TEXT_INVALID);
        }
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

    private static boolean isForbidden(int codePoint) {
        return Character.getType(codePoint) == Character.CONTROL && codePoint != '\n' && codePoint != '\t';
    }
}
