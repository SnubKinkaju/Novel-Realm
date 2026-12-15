package com.novelrealm.module.catalog.extension;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ExtensionsProperties.class)
class ExtensionsConfig {

    @Bean
    ExtensionIndexService extensionIndexService(ExtensionIndexClient client) {
        return new ExtensionIndexService(client, Clock.systemUTC());
    }
}
