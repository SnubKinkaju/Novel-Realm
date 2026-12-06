package com.novelrealm.platform.stream;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder;

/**
 * The server-sent event streams open on this instance, grouped by topic, such as the bell of one user or the
 * discussion of one chapter. They live in memory: an instance only reaches the clients connected to it, which is the
 * whole audience while the API runs as one instance.
 *
 * <p>A stream ends after {@link #TIMEOUT}, and its client reconnects. A comment line {@code :ping} goes to a stream as
 * it opens, then to every stream every 25 seconds, so that no proxy closes a quiet connection and a client that left
 * is found out at the next write.
 * The writes run on the threads of {@link #EXECUTOR}, never on the thread that publishes: a slow client never holds a
 * request or a transaction. A stream that completes, times out, fails, or cannot be written to leaves its topic.
 *
 * <p>A stream may name the device that opened it. A device reads one stream of a topic at a time, so the stream it opens
 * replaces the one it opened before, which it has stopped reading, without waiting for a write to find that out.
 */
@Service
public class EventStreamService {

    /** The name of the executor bean that writes to the streams. */
    public static final String EXECUTOR = "eventStreamExecutor";

    public static final Duration TIMEOUT = Duration.ofMinutes(30);

    /** Asks the proxies in front of the API, nginx first, to pass each event through at once rather than buffer it. */
    static final String NO_PROXY_BUFFERING = "X-Accel-Buffering";

    private static final Logger log = LoggerFactory.getLogger(EventStreamService.class);

    private static final long HEARTBEAT_SECONDS = 25;
    private static final String PING = "ping";

    private final Map<String, Deque<Stream>> streams = new ConcurrentHashMap<>();
    private final Executor executor;

    EventStreamService(@Qualifier(EXECUTOR) Executor executor) {
        this.executor = executor;
    }

    /**
     * The response that opens a stream: the emitter, with the headers that keep the events out of every cache and
     * buffer on the way.
     */
    public static ResponseEntity<SseEmitter> response(SseEmitter emitter) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .header(NO_PROXY_BUFFERING, "no")
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .body(emitter);
    }

    /**
     * Opens a stream on the topic. Past {@code limit} streams on it, the oldest are completed: a user who opens the
     * site in a sixth tab closes the stream of the first rather than holding connections without end.
     */
    public SseEmitter open(String topic, int limit) {
        return open(topic, null, limit);
    }

    /**
     * Opens the stream of a device on the topic, which completes the stream the same device opened there before. A
     * device kept to one stream, the limit only bounds the devices: past it, the oldest streams are completed.
     */
    public SseEmitter open(String topic, @Nullable String device, int limit) {
        SseEmitter emitter = newEmitter();
        emitter.onCompletion(() -> leave(topic, emitter));
        emitter.onTimeout(() -> {
            leave(topic, emitter);
            emitter.complete();
        });
        emitter.onError(error -> leave(topic, emitter));

        List<Stream> evicted = new ArrayList<>();
        streams.compute(topic, (key, open) -> {
            Deque<Stream> joined = open == null ? new ConcurrentLinkedDeque<>() : open;
            joined.stream().filter(stream -> stream.openedBy(device)).forEach(evicted::add);
            joined.removeAll(evicted);
            joined.addLast(new Stream(emitter, device));

            while (joined.size() > limit) {
                evicted.add(joined.pollFirst());
            }

            return joined;
        });

        // Outside compute: completing an emitter runs its callbacks, which update this same topic.
        evicted.forEach(stream -> stream.emitter().complete());

        // A first ping sends the headers at once: without it they wait for the first event, and the client for them.
        send(topic, emitter, SseEmitter.event().comment(PING));

        return emitter;
    }

    /**
     * Sends the event to every stream of the topic, from the threads of the streams. The data is computed there, once
     * for all the streams, and only when the topic has a stream: a topic nobody listens to costs nothing.
     */
    public void publish(String topic, String name, Supplier<?> data) {
        if (!streams.containsKey(topic)) {
            return;
        }

        executor.execute(() -> deliver(topic, name, data));
    }

    /** Completes every stream of the topic, such as those of an account just deleted. */
    public void close(String topic) {
        Deque<Stream> closed = streams.remove(topic);

        if (closed != null) {
            closed.forEach(stream -> stream.emitter().complete());
        }
    }

    @Scheduled(fixedRate = HEARTBEAT_SECONDS, timeUnit = TimeUnit.SECONDS)
    void heartbeat() {
        if (streams.isEmpty()) {
            return;
        }

        executor.execute(() -> streams.forEach((topic, open) ->
                open.forEach(stream -> send(topic, stream.emitter(), SseEmitter.event().comment(PING)))));
    }

    /**
     * Completes every stream when the application stops, before the web server waits for the requests under way: an
     * open stream would otherwise hold the graceful shutdown until its end.
     */
    @EventListener(ContextClosedEvent.class)
    void closeAll() {
        List.copyOf(streams.keySet()).forEach(this::close);
    }

    int openStreams(String topic) {
        Deque<Stream> open = streams.get(topic);

        return open == null ? 0 : open.size();
    }

    SseEmitter newEmitter() {
        return new SseEmitter(TIMEOUT.toMillis());
    }

    private void deliver(String topic, String name, Supplier<?> data) {
        Deque<Stream> open = streams.get(topic);

        if (open == null) {
            return;
        }

        Object payload;

        try {
            payload = data.get();
        } catch (RuntimeException failure) {
            log.warn("Event {} of a stream not sent: its data could not be read", name, failure);

            return;
        }

        // One builder per stream: a builder is consumed by the send it is given to.
        open.forEach(stream -> send(topic, stream.emitter(),
                SseEmitter.event().name(name).data(payload, MediaType.APPLICATION_JSON)));
    }

    private void send(String topic, SseEmitter emitter, SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException failure) {
            leave(topic, emitter);
            emitter.completeWithError(failure);
        }
    }

    private void leave(String topic, SseEmitter emitter) {
        streams.computeIfPresent(topic, (key, open) -> {
            open.removeIf(stream -> stream.emitter() == emitter);

            return open.isEmpty() ? null : open;
        });
    }

    private record Stream(SseEmitter emitter, @Nullable String device) {

        boolean openedBy(@Nullable String other) {
            return device != null && device.equals(other);
        }
    }
}
