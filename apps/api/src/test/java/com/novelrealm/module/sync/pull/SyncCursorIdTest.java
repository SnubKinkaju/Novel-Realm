package com.novelrealm.module.sync.pull;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.novelrealm.module.sync.pull.SyncCursorId.Phase;

class SyncCursorIdTest {

    @Test
    void noCursorStartsAFirstPullAtTheMembersLastSeq() {
        assertThat(SyncCursorId.parse(null, 42, 7))
                .contains(new SyncCursorId(Phase.SETTINGS, 0, 42, 7));
    }

    @Test
    void aCursorReadsBackAsTheServerWroteIt() {
        SyncCursorId cursor = new SyncCursorId(Phase.CHAPTERS, 12, 40, 3);

        assertThat(SyncCursorId.parse(cursor.text(), 42, 7)).contains(cursor);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "x.1.1.0", "i.1.1", "i.-1.1.0", "i.43.1.0", "n.1.43.0", "i.1.1.8", "c.41.40.0"})
    void aCursorTheServerCannotFollowIsRefused(String text) {
        assertThat(SyncCursorId.parse(text, 42, 7)).isEmpty();
    }
}
