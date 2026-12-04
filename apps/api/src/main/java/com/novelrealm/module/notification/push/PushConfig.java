package com.novelrealm.module.notification.push;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;

/**
 * The push of the server, and the threads that send it. Without credentials, or with credentials it cannot read, the
 * server sends no push and says so once at startup: the rest of the API never depends on FCM. The queue of the threads
 * is bounded, and a push that finds it full is dropped: the bell still holds the notification.
 */
@Configuration
@EnableConfigurationProperties(PushProperties.class)
class PushConfig {

    static final String PUSH_EXECUTOR = "pushExecutor";

    private static final Logger log = LoggerFactory.getLogger(PushConfig.class);

    private static final int PUSH_THREADS = 2;
    private static final int QUEUED_PUSHES = 1_000;
    private static final String THREAD_PREFIX = "push-";

    @Bean
    PushPort pushPort(PushProperties properties) {
        String encoded = properties.credentialsBase64().strip();

        if (encoded.isEmpty()) {
            log.info("Push notifications are off: FIREBASE_CREDENTIALS_BASE64 is not set");

            return new NoopPushAdapter();
        }

        try {
            GoogleCredentials credentials = GoogleCredentials
                    .fromStream(new ByteArrayInputStream(Base64.getDecoder().decode(encoded)))
                    .createScoped(FcmPushAdapter.SCOPE);

            if (!(credentials instanceof ServiceAccountCredentials account) || account.getProjectId() == null) {
                log.error("Push notifications are off: FIREBASE_CREDENTIALS_BASE64 is not the key of a service account");

                return new NoopPushAdapter();
            }

            log.info("Push notifications go through FCM, project {}", account.getProjectId());

            return new FcmPushAdapter(properties.endpoint(), credentials, account.getProjectId());
        } catch (IOException | IllegalArgumentException ex) {
            log.error("Push notifications are off: FIREBASE_CREDENTIALS_BASE64 cannot be read ({})",
                    ex.getClass().getSimpleName());
            return new NoopPushAdapter();
        }
    }

    @Bean(name = PUSH_EXECUTOR)
    Executor pushExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(PUSH_THREADS);
        executor.setMaxPoolSize(PUSH_THREADS);
        executor.setQueueCapacity(QUEUED_PUSHES);
        executor.setThreadNamePrefix(THREAD_PREFIX);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        executor.initialize();

        return executor;
    }
}
