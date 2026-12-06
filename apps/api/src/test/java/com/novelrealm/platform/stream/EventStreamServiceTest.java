package com.novelrealm.platform.stream;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class EventStreamServiceTest {

    private static final String BELL = "notifications:1";
    private static final String OTHER_BELL = "notifications:2";
    private static final int LIMIT = 5;
    private static final String PING = ":ping\n\n";

    private final List<RecordingEmitter> emitters = new ArrayList<>();
    private final EventStreamService streams = new EventStreamService(Runnable::run) {
        @Override
        SseEmitter newEmitter() {
            RecordingEmitter emitter = new RecordingEmitter();
            emitters.add(emitter);

            return emitter;
        }
    };

    @Test
    void aStreamIsPingedAsItOpensSoThatItsHeadersLeaveAtOnce() {
        streams.open(BELL, LIMIT);

        assertThat(emitters.getLast().sent).containsExactly(PING);
    }

    @Test
    void anEventReachesEveryStreamOfItsTopicAndNoOther() {
        RecordingEmitter firstTab = open(BELL);
        RecordingEmitter secondTab = open(BELL);
        RecordingEmitter otherUser = open(OTHER_BELL);

        streams.publish(BELL, "notification", () -> "payload");

        assertThat(firstTab.sent).containsExactly("event:notification\ndata:payload\n\n");
        assertThat(secondTab.sent).containsExactly("event:notification\ndata:payload\n\n");
        assertThat(otherUser.sent).isEmpty();
    }

    @Test
    void aTopicWithoutStreamReadsNoData() {
        List<String> reads = new ArrayList<>();

        streams.publish(BELL, "notification", () -> reads.add("read"));

        assertThat(reads).isEmpty();
    }

    @Test
    void anEventWhoseDataCannotBeReadIsDroppedWithoutClosingTheStream() {
        RecordingEmitter tab = open(BELL);

        streams.publish(BELL, "notification", () -> {
            throw new IllegalStateException("database down");
        });

        assertThat(tab.sent).isEmpty();
        assertThat(tab.completed).isFalse();
        assertThat(streams.openStreams(BELL)).isEqualTo(1);
    }

    @Test
    void aStreamOpenedPastTheLimitClosesTheOldest() {
        List<RecordingEmitter> tabs = new ArrayList<>();

        for (int tab = 0; tab <= LIMIT; tab++) {
            tabs.add(open(BELL));
        }

        assertThat(tabs.getFirst().completed).isTrue();
        assertThat(tabs.subList(1, tabs.size())).noneMatch(tab -> tab.completed);
        assertThat(streams.openStreams(BELL)).isEqualTo(LIMIT);
    }

    @Test
    void aDeviceThatOpensAStreamAgainEndsItsPreviousOneOnly() {
        RecordingEmitter phone = open(BELL, "phone");
        RecordingEmitter tablet = open(BELL, "tablet");

        RecordingEmitter phoneAgain = open(BELL, "phone");

        assertThat(phone.completed).isTrue();
        assertThat(tablet.completed).isFalse();
        assertThat(phoneAgain.completed).isFalse();
        assertThat(streams.openStreams(BELL)).isEqualTo(2);
    }

    @Test
    void aDeviceReconnectingPastTheLimitNeverEvictsTheOtherDevices() {
        List<RecordingEmitter> others = new ArrayList<>();

        for (int device = 1; device < LIMIT; device++) {
            others.add(open(BELL, "device-" + device));
        }

        for (int reconnection = 0; reconnection < LIMIT * 2; reconnection++) {
            open(BELL, "phone");
        }

        assertThat(others).noneMatch(other -> other.completed);
        assertThat(streams.openStreams(BELL)).isEqualTo(LIMIT);
    }

    @Test
    void theSameDeviceOnAnotherTopicKeepsBothStreams() {
        RecordingEmitter mine = open(BELL, "phone");
        RecordingEmitter other = open(OTHER_BELL, "phone");

        assertThat(mine.completed).isFalse();
        assertThat(other.completed).isFalse();
    }

    @Test
    void aStreamThatCannotBeWrittenLeavesItsTopicAndTheOthersStillReceive() {
        RecordingEmitter gone = open(BELL);
        RecordingEmitter tab = open(BELL);
        gone.failing = true;

        streams.publish(BELL, "notification", () -> "first");
        streams.publish(BELL, "notification", () -> "second");

        assertThat(gone.failedWithError).isTrue();
        assertThat(tab.sent).hasSize(2);
        assertThat(streams.openStreams(BELL)).isEqualTo(1);
    }

    @Test
    void aStreamThatCompletesTimesOutOrFailsLeavesItsTopic() {
        RecordingEmitter completed = open(BELL);
        RecordingEmitter timedOut = open(BELL);
        RecordingEmitter failed = open(BELL);

        completed.completionCallback.run();
        timedOut.timeoutCallback.run();
        failed.errorCallback.accept(new IOException("Broken pipe"));

        assertThat(timedOut.completed).isTrue();
        assertThat(streams.openStreams(BELL)).isZero();
    }

    @Test
    void theHeartbeatPingsEveryOpenStream() {
        RecordingEmitter tab = open(BELL);
        RecordingEmitter otherUser = open(OTHER_BELL);

        streams.heartbeat();

        assertThat(tab.sent).containsExactly(PING);
        assertThat(otherUser.sent).containsExactly(PING);
    }

    @Test
    void closingATopicCompletesItsStreamsOnly() {
        RecordingEmitter tab = open(BELL);
        RecordingEmitter otherUser = open(OTHER_BELL);

        streams.close(BELL);

        assertThat(tab.completed).isTrue();
        assertThat(otherUser.completed).isFalse();
        assertThat(streams.openStreams(BELL)).isZero();
    }

    @Test
    void stoppingTheApplicationCompletesEveryStream() {
        RecordingEmitter tab = open(BELL);
        RecordingEmitter otherUser = open(OTHER_BELL);

        streams.closeAll();

        assertThat(tab.completed).isTrue();
        assertThat(otherUser.completed).isTrue();
        assertThat(streams.openStreams(OTHER_BELL)).isZero();
    }

    @Test
    void theResponseOfAStreamKeepsItOutOfCachesAndProxyBuffers() {
        SseEmitter emitter = new SseEmitter();

        ResponseEntity<SseEmitter> response = EventStreamService.response(emitter);

        assertThat(response.getBody()).isSameAs(emitter);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL))
                .isEqualTo(CacheControl.noCache().getHeaderValue());
        assertThat(response.getHeaders().getFirst("X-Accel-Buffering")).isEqualTo("no");
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.TEXT_EVENT_STREAM);
    }

    @Test
    void aStreamLastsHalfAnHour() {
        open(BELL);

        assertThat(emitters.getFirst().getTimeout()).isEqualTo(30 * 60 * 1_000L);
    }

    /** Opens a stream and forgets the ping of its opening, which a test of its own covers. */
    private RecordingEmitter open(String topic) {
        return open(topic, null);
    }

    private RecordingEmitter open(String topic, @Nullable String device) {
        streams.open(topic, device, LIMIT);
        RecordingEmitter emitter = emitters.getLast();
        emitter.sent.clear();

        return emitter;
    }

    /** An emitter outside any request, which records what it is sent and holds its callbacks for the test to run. */
    private static final class RecordingEmitter extends SseEmitter {

        private final List<String> sent = new ArrayList<>();
        private Runnable completionCallback = () -> { };
        private Runnable timeoutCallback = () -> { };
        private Consumer<Throwable> errorCallback = error -> { };
        private boolean failing;
        private boolean completed;
        private boolean failedWithError;

        RecordingEmitter() {
            super(EventStreamService.TIMEOUT.toMillis());
        }

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            if (failing) {
                throw new IOException("Broken pipe");
            }

            sent.add(builder.build().stream()
                    .map(part -> String.valueOf(part.getData()))
                    .collect(Collectors.joining()));
        }

        @Override
        public synchronized void onCompletion(Runnable callback) {
            completionCallback = callback;
        }

        @Override
        public synchronized void onTimeout(Runnable callback) {
            timeoutCallback = callback;
        }

        @Override
        public synchronized void onError(Consumer<Throwable> callback) {
            errorCallback = callback;
        }

        @Override
        public synchronized void complete() {
            completed = true;
            completionCallback.run();
        }

        @Override
        public synchronized void completeWithError(Throwable failure) {
            failedWithError = true;
            errorCallback.accept(failure);
        }
    }
}
