package com.novelrealm.module.messaging.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import com.novelrealm.module.messaging.composition.MessageKind;
import com.novelrealm.module.messaging.delivery.MessagingPushService.PushRow;

class MessagingPushServiceTest {

    @ParameterizedTest
    @CsvSource({
            "TEXT,TEXT,A reader’s message", "GIF,GIF,GIF", "NOVEL,NOVEL,Roman partagé",
            "CHAPTER,CHAPTER,Chapitre partagé", "QUOTE,QUOTE,Citation partagée", "POST,POST,Publication partagée"
    })

    void visiblePreviewsSupplyTheKindAndTheLegacyText(MessageKind kind, String expectedKind, String expectedPreview) {
        var row = new PushRow(1, kind, "  A reader’s   message  ", true);

        assertThat(row.previewKind()).isEqualTo(expectedKind);
        assertThat(row.preview()).isEqualTo(expectedPreview);
    }

    @ParameterizedTest
    @EnumSource(MessageKind.class)
    void disabledPreviewsHideBothTheContentAndItsKind(MessageKind kind) {
        var row = new PushRow(1, kind, "Private text", false);

        assertThat(row.previewKind()).isEqualTo("HIDDEN");
        assertThat(row.preview()).isEqualTo("Nouveau message");
    }
}
