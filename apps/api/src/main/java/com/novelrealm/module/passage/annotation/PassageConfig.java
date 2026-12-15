package com.novelrealm.module.passage.annotation;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(PassageProperties.class)
public class PassageConfig {
}
