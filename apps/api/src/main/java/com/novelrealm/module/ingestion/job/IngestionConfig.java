package com.novelrealm.module.ingestion.job;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import com.novelrealm.module.ingestion.source.IngestionProperties;

/**
 * The background thread of the ingestion, which runs the imports and the full runs, the scheduled ones included. The
 * thread is single: ingestion is sequential work that spares its source, and the thread exists so that neither the
 * admin endpoints nor the scheduler wait for a run. Its queue is bounded, and a full queue rejects the task rather than
 * running it on the calling thread.
 */
@Configuration
@EnableAsync
@EnableConfigurationProperties(IngestionProperties.class)
class IngestionConfig {

    static final String INGESTION_EXECUTOR = "ingestionExecutor";

    private static final int INGESTION_THREADS = 1;
    private static final int QUEUED_TASKS = 50;
    private static final String THREAD_PREFIX = "ingestion-";

    @Bean(name = INGESTION_EXECUTOR)
    Executor ingestionExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(INGESTION_THREADS);
        executor.setMaxPoolSize(INGESTION_THREADS);
        executor.setQueueCapacity(QUEUED_TASKS);
        executor.setThreadNamePrefix(THREAD_PREFIX);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();

        return executor;
    }
}
