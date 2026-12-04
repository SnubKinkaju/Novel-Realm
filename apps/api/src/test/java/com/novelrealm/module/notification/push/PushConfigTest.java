package com.novelrealm.module.notification.push;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import org.junit.jupiter.api.Test;

class PushConfigTest {

    private static final String ENDPOINT = "https://fcm.googleapis.com";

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
