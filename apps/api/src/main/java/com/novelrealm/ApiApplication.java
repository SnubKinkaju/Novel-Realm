package com.novelrealm;

import org.jspecify.annotations.NullMarked;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.modulith.Modulithic;
import org.springframework.scheduling.annotation.EnableScheduling;

/** The scheduled jobs of every module share the scheduler of {@code spring.task.scheduling}. */
@SpringBootApplication
@Modulithic(systemName = "Novel Realm")
@EnableScheduling
@NullMarked
public class ApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiApplication.class, args);
    }
}
