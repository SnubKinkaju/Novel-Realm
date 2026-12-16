package com.novelrealm.module.notification.push;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.novelrealm.module.notification.device.PushDeviceService;
import com.novelrealm.module.sync.change.SyncChangedEvent;

/**
 * Tells a member's devices that their reading changed on another, by a silent message that starts a pull, once the
 * batch is committed. A member who reads sends a batch every few seconds: the devices hear at most once every
 * {@link #THROTTLE}, the changes in between sent together at its end. A change one device alone pushed does not ring
 * that device, which holds it already; a device whose channels are off still hears, as it does for a read notification.
 * The throttle is held in memory, by the one instance of the API.
 */
@Component
class SyncPushListener {

    static final Duration THROTTLE = Duration.ofSeconds(30);
    static final String READING = "reading";
    static final String READING_SYNC = "reading-sync";

    private final PushDeviceService devices;
    private final PushDispatchListener dispatcher;
    private final TaskScheduler scheduler;
    private final Map<Long, Throttle> members = new ConcurrentHashMap<>();

    SyncPushListener(PushDeviceService devices, PushDispatchListener dispatcher, TaskScheduler scheduler) {
        this.devices = devices;
        this.dispatcher = dispatcher;
        this.scheduler = scheduler;
    }

    /** The message is sent from the scheduler, which logs what it throws: nobody waits for its future. */
    @SuppressWarnings("FutureReturnValueIgnored")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void changed(SyncChangedEvent event) {
        Throttle throttle = members.computeIfAbsent(event.userId(), member -> new Throttle());
        Instant due = throttle.add(event.deviceId(), scheduler.getClock().instant());

        if (due != null) {
            scheduler.schedule(() -> send(event.userId(), throttle), due);
        }
    }

    private void send(long userId, Throttle throttle) {
        Set<UUID> pushers = throttle.drain(scheduler.getClock().instant());
        Map<String, String> data = Map.of("recipientId", String.valueOf(userId), "sync", READING);

        dispatcher.submit(userId, () -> {
            List<String> tokens = pushers.size() == 1
                    ? devices.tokensExcept(userId, pushers.iterator().next())
                    : devices.tokensOf(userId);
            tokens.forEach(token -> dispatcher.send(new PushRequest(token, data, false, READING_SYNC)));
        });
    }

    /** The devices that pushed since the last message to a member, and when it went. */
    private static final class Throttle {

        private final Set<UUID> pushers = new HashSet<>();
        private @Nullable Instant lastSent;
        private boolean scheduled;

        /** Notes a device that pushed, and answers when the message goes, null when one is due already. */
        synchronized @Nullable Instant add(UUID device, Instant now) {
            pushers.add(device);

            if (scheduled) {
                return null;
            }

            scheduled = true;
            Instant next = lastSent == null ? now : lastSent.plus(THROTTLE);

            return next.isAfter(now) ? next : now;
        }

        synchronized Set<UUID> drain(Instant now) {
            Set<UUID> drained = Set.copyOf(pushers);
            pushers.clear();
            scheduled = false;
            lastSent = now;

            return drained;
        }
    }
}
