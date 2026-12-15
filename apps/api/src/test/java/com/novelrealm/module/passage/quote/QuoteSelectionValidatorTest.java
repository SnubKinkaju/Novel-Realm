package com.novelrealm.module.passage.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.QuoteSpan;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.platform.web.ApiException;

class QuoteSelectionValidatorTest {

    @Test
    void acceptsTheTextOfSeveralParagraphsAndNoTextAtAll() {
        assertThatCode(() -> QuoteSelectionValidator.requireQuotable("She drew.\n\n\tHer blade 🌙"))
                .doesNotThrowAnyException();
        assertThatCode(() -> QuoteSelectionValidator.requireQuotable(null)).doesNotThrowAnyException();
    }

    @Test
    void refusesABlankTextOrOneWithAnotherControlCharacter() {
        for (String text : new String[]{" \n ", "She\u0000drew", "She\rdrew", "She\u001Bdrew"}) {
            assertThatThrownBy(() -> QuoteSelectionValidator.requireQuotable(text))
                    .isInstanceOfSatisfying(ApiException.class, error ->
                            assertThat(error.code()).isEqualTo(PassageErrorKind.QUOTE_TEXT_INVALID));
        }
    }

    @Test
    void keepsTheSelectionAsTheAppSentItWhenThereIsNoTextToCutItFrom() {
        String hash = ChapterCatalogService.hashBlock("A");

        assertThat(QuoteSelectionValidator.sentQuotation(selection(2, 2, " She drew. ", null)))
                .isEqualTo(new Quotation(3, 12, "She drew.", null));
        assertThat(QuoteSelectionValidator.sentQuotation(selection(2, 4, "She drew.\n\nHer blade", hash)))
                .isEqualTo(new Quotation(3, 12, "She drew.\n\nHer blade", new QuoteSpan(4, hash)));
    }

    @Test
    void refusesASelectionWithoutTextBackwardsOrOverSeveralBlocksWithoutTheHashOfItsRange() {
        assertThatThrownBy(() -> QuoteSelectionValidator.sentQuotation(selection(2, 2, null, null)))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.SELECTION_EMPTY));
        assertThatThrownBy(() -> QuoteSelectionValidator.sentQuotation(selection(2, 1, "She drew.", null)))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER));
        assertThatThrownBy(() -> QuoteSelectionValidator.sentQuotation(selection(2, 4, "She drew.", null)))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.ANCHOR_INVALID));
    }

    @Test
    void hashesARangeFromTheHashesOfItsBlocksPutEndToEnd() {
        List<String> hashes = QuoteSelectionValidator.blockHashes(List.of("A", "  B   two "));

        assertThat(hashes).containsExactly(ChapterCatalogService.hashBlock("A"), ChapterCatalogService.hashBlock("B two"));
        assertThat(PassageAnchorService.rangeHash(hashes))
                .isEqualTo(ChapterCatalogService.hashBlock(hashes.get(0) + hashes.get(1)))
                .matches("[0-9a-f]{16}");
    }

    private static CreateQuoteRequest selection(
            int first, int last, @Nullable String text, @Nullable String rangeHash) {
        return new CreateQuoteRequest(first, 3, 12, last, text, ChapterCatalogService.hashBlock("A"), null, null, null,
                rangeHash);
    }
}
