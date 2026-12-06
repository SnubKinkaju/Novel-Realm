package com.novelrealm.platform.storage;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves the upload directory under {@code /uploads/**}, which the security chain leaves public: the file names hold a
 * random UUID, so a file never changes under its name and the clients keep it for a year without asking again.
 */
@Configuration
class UploadsConfig implements WebMvcConfigurer {

    private static final String UPLOADS_PATTERN = "/uploads/**";
    private static final Duration KEPT_FOR = Duration.ofDays(365);

    private final Path root;

    UploadsConfig(@Value("${app.upload-dir:uploads}") String uploadDirectory) {
        this.root = Paths.get(uploadDirectory).toAbsolutePath().normalize();
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler(UPLOADS_PATTERN)
                .addResourceLocations("file:" + root + "/")
                .setCacheControl(CacheControl.maxAge(KEPT_FOR).cachePublic().immutable());
    }
}
