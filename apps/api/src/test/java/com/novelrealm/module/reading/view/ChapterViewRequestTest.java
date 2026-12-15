package com.novelrealm.module.reading.view;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.reading.view.ChapterViewRequest.ChapterDirection;

class ChapterViewRequestTest {

    @Test
    void anAccountThatNeverChoseAnOrderSeesTheNewestChaptersFirst() {
        ChapterViewRequest chosen = new ChapterViewRequest(null, true, null, null, null);
        ChapterViewRequest account = chosen.inherit(ChapterViewRequest.DEFAULT);

        assertThat(account.sortDirection()).isEqualTo(ChapterDirection.DESC);
        assertThat(account.bookmarkedOnly()).isTrue();
    }
}
