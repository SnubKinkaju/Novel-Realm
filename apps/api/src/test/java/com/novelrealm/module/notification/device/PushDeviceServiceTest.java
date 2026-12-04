package com.novelrealm.module.notification.device;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.notification.bell.NotificationType;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, PushDeviceService.class})
class PushDeviceServiceTest {

    private static final String ALICE = "alice@example.com";
    private static final String BOB = "bob@example.com";
    private static final String TOKEN = "token-of-the-phone";

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private PushDeviceService devices;

    @Autowired
    private PushDeviceRepository deviceRepository;

    @MockitoBean
    private UserDirectoryService userDirectory;

    private long alice;
    private long bob;

    @BeforeEach
    void seed() {
        alice = insertUser("alice");
        bob = insertUser("bob");
        when(userDirectory.requireIdByEmail(ALICE)).thenReturn(alice);
        when(userDirectory.requireIdByEmail(BOB)).thenReturn(bob);
    }

    @Test
    void aDeviceRegisteredRingsForItsUser() {
        devices.register(ALICE, request(TOKEN, true, true));

        assertThat(devices.tokensShowing(alice, NotificationType.COMMENT_REPLY)).containsExactly(TOKEN);
        assertThat(devices.tokensShowing(bob, NotificationType.COMMENT_REPLY)).isEmpty();
    }

    @Test
    void aTokenRegisteredFromAnotherAccountMovesToIt() {
        devices.register(ALICE, request(TOKEN, true, true));

        devices.register(BOB, request(TOKEN, true, true));

        assertThat(deviceRepository.count()).isEqualTo(1);
        assertThat(devices.tokensShowing(alice, NotificationType.MENTION)).isEmpty();
        assertThat(devices.tokensShowing(bob, NotificationType.MENTION)).containsExactly(TOKEN);
    }

    @Test
    void aDeviceRingsOnlyForTheChannelsItShows() {
        devices.register(ALICE, request(TOKEN, true, false));

        assertThat(devices.tokensShowing(alice, NotificationType.MENTION)).isEmpty();
        assertThat(devices.tokensShowing(alice, NotificationType.NEW_CHAPTER)).containsExactly(TOKEN);
    }

    @Test
    void theReactionsRingOnTheirOwnChannel() {
        devices.register(ALICE, new PushDeviceRequest(TOKEN, true, true, false, true, "1.5.0"));

        assertThat(devices.tokensShowing(alice, NotificationType.REACTION)).isEmpty();
        assertThat(devices.tokensShowing(alice, NotificationType.COMMENT_REPLY)).containsExactly(TOKEN);
    }

    @Test
    void anAccountKeepsItsTenDevicesSeenLatest() {
        for (int device = 0; device <= PushDeviceService.MAX_DEVICES_PER_USER; device++) {
            devices.register(ALICE, request("token-" + device, true, true));
        }

        devices.register(BOB, request("bob-phone", true, true));

        assertThat(devices.tokensShowing(alice, NotificationType.MENTION))
                .hasSize(PushDeviceService.MAX_DEVICES_PER_USER)
                .doesNotContain("token-0")
                .contains("token-1", "token-" + PushDeviceService.MAX_DEVICES_PER_USER);
        assertThat(devices.tokensShowing(bob, NotificationType.MENTION)).containsExactly("bob-phone");
    }

    @Test
    void aDeviceWhoseNotificationsAreOffNeverRings() {
        devices.register(ALICE, request(TOKEN, false, true));

        assertThat(devices.tokensShowing(alice, NotificationType.COMMENT_REPLY)).isEmpty();
    }

    @Test
    void anAccountRemovesOnlyItsOwnDevice() {
        devices.register(ALICE, request(TOKEN, true, true));

        devices.remove(BOB, TOKEN);
        assertThat(deviceRepository.count()).isEqualTo(1);

        devices.remove(ALICE, TOKEN);
        assertThat(deviceRepository.count()).isZero();
    }

    @Test
    void aTokenThatFcmNoLongerKnowsIsForgotten() {
        devices.register(ALICE, request(TOKEN, true, true));

        devices.forget(TOKEN);

        assertThat(deviceRepository.count()).isZero();
    }

    @Test
    void theDevicesUnseenForMonthsAreForgotten() {
        devices.register(ALICE, request(TOKEN, true, true));
        devices.register(BOB, request("recent", true, true));
        entities.getEntityManager()
                .createNativeQuery("UPDATE push_device SET last_seen_at = now() - interval '61 days' WHERE token = :t")
                .setParameter("t", TOKEN)
                .executeUpdate();

        int forgotten = devices.forgetUnseen();

        assertThat(forgotten).isEqualTo(1);
        assertThat(deviceRepository.findByToken("recent")).isPresent();
    }

    private static PushDeviceRequest request(String token, boolean notificationsEnabled, boolean socialEnabled) {
        return new PushDeviceRequest(token, notificationsEnabled, socialEnabled, true, true, "1.5.0");
    }

    private long insertUser(String pseudo) {
        var query = entities.getEntityManager().createNativeQuery("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES (:pseudo, :email, 'LOCAL', now(), now()) RETURNING id
                """);
        Map.of("pseudo", pseudo, "email", pseudo + "@example.com").forEach(query::setParameter);

        return ((Number) query.getSingleResult()).longValue();
    }
}
