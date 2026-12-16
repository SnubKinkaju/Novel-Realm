package com.novelrealm.module.passage.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import com.novelrealm.module.passage.annotation.AnchorRequestTest.BlockHashes;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.QuoteSpan;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.platform.web.ApiException;

class QuoteSelectionValidatorTest {

    @Test
    void acceptsTheTextOfSeveralParagraphsWithItsLineBreaksAndTabulations() {
        String hash = BlockHashes.of("A");

        assertThatCode(() -> QuoteSelectionValidator.sentQuotation(selection(2, 4, "She drew.\n\n\tHer blade 🌙", hash)))
                .doesNotThrowAnyException();
    }

    @Test
    void refusesATextWithAnotherControlCharacter() {
        for (String text : new String[]{"She\u0000drew", "She\rdrew", "She\u001Bdrew"}) {
            assertThatThrownBy(() -> QuoteSelectionValidator.sentQuotation(selection(2, 2, text, null)))
                    .isInstanceOfSatisfying(ApiException.class, error ->
                            assertThat(error.code()).isEqualTo(PassageErrorKind.QUOTE_TEXT_INVALID));
        }
    }

    @Test
    void keepsTheSelectionAsTheAppSentItWhenThereIsNoTextToCutItFrom() {
        String hash = BlockHashes.of("A");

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
        assertThatThrownBy(() -> QuoteSelectionValidator.sentQuotation(selection(2, 2, " \n ", null)))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.SELECTION_EMPTY));
        assertThatThrownBy(() -> QuoteSelectionValidator.sentQuotation(selection(2, 1, "She drew.", null)))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER));
        assertThatThrownBy(() -> QuoteSelectionValidator.sentQuotation(selection(2, 4, "She drew.", null)))
                .isInstanceOfSatisfying(ApiException.class, error ->
                        assertThat(error.code()).isEqualTo(PassageErrorKind.ANCHOR_INVALID));
    }

    private static CreateQuoteRequest selection(
            int first, int last, @Nullable String text, @Nullable String rangeHash) {
        return new CreateQuoteRequest(first, 3, 12, last, text, BlockHashes.of("A"), null, null,
                rangeHash);
    }
}
