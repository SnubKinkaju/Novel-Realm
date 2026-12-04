package com.novelrealm.module.notification.push;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class PushConfigTest {

    private static final String ENDPOINT = "https://fcm.googleapis.com";

    @Test
    void aPushThatFindsTheQueueFullIsDroppedWithAWarningAtMostOnceAMinute(CapturedOutput output) {
        AtomicLong clock = new AtomicLong(1_000_000L);
        RejectedExecutionHandler handler = PushConfig.dropWithWarning(clock::get);

        handler.rejectedExecution(() -> { }, null);
        clock.addAndGet(30_000L);
        handler.rejectedExecution(() -> { }, null);
        clock.addAndGet(31_000L);
        handler.rejectedExecution(() -> { }, null);

        assertThat(output.getOut().split("The push queue is full", -1)).hasSize(3);
        assertThat(output.getOut()).contains("1 push(es) dropped").contains("2 push(es) dropped");
    }

    @Test
    void withoutCredentialsTheServerSendsNoPush() {
        PushPort port = new PushConfig().pushPort(new PushProperties("", ENDPOINT));

        assertThat(port).isInstanceOf(NoopPushAdapter.class);
        assertThat(port.send(new PushRequest("t", Map.of(), true, "social"))).isEqualTo(PushStatus.DISABLED);
    }

    @Test
    void credentialsThatCannotBeReadLeaveTheApiUp() {
        assertThat(new PushConfig().pushPort(new PushProperties("not base64 !", ENDPOINT)))
                .isInstanceOf(NoopPushAdapter.class);
    }

    @Test
    void aKeyThatIsNotOfAServiceAccountLeavesTheApiUp() {
        String userKey = "{\"type\": \"authorized_user\", \"client_id\": \"a\", \"client_secret\": \"b\", "
                + "\"refresh_token\": \"c\"}";
        String encoded = Base64.getEncoder().encodeToString(userKey.getBytes(StandardCharsets.UTF_8));

        assertThat(new PushConfig().pushPort(new PushProperties(encoded, ENDPOINT))).isInstanceOf(NoopPushAdapter.class);
    }
}
