package com.novelrealm.platform.stream;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionHandler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * The threads that write the events to the streams, so that a request committing a change never waits for a slow
 * client. The queue is bounded, and an event that finds it full is dropped: a client only misses a hint to refetch,
 * which the next event or its next reconnection makes up for.
 */
@Configuration
class EventStreamConfig {

    private static final Logger log = LoggerFactory.getLogger(EventStreamConfig.class);

    private static final int STREAM_THREADS = 2;
    private static final int QUEUED_SENDS = 1_000;
    private static final String THREAD_PREFIX = "event-stream-";

    @Bean(name = EventStreamService.EXECUTOR)
    Executor eventStreamExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(STREAM_THREADS);
        executor.setMaxPoolSize(STREAM_THREADS);
        executor.setQueueCapacity(QUEUED_SENDS);
        executor.setThreadNamePrefix(THREAD_PREFIX);
        executor.setRejectedExecutionHandler(dropAndWarn());
        executor.initialize();

        return executor;
    }

    static RejectedExecutionHandler dropAndWarn() {
        return (task, executor) -> log.warn("Event stream queue full: one event dropped");
    }
}
