package com.novelrealm.module.account.throttle;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ThrottleProperties.class)
class ThrottleConfig {

    @Bean
    AttemptThrottleService attemptThrottleService(ThrottleProperties limits) {
        return new AttemptThrottleService(limits, Clock.systemUTC());
    }
}
