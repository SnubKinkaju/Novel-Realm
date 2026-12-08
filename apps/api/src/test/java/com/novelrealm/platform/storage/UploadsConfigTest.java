package com.novelrealm.platform.storage;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@SpringJUnitWebConfig(UploadsConfigTest.Web.class)
class UploadsConfigTest {

    private static final String AVATAR = "avatars/u7-0f0e3c6a-5b7d-4c1e-9a2f-3d4b5c6d7e8f.png";
    private static final Path UPLOADS = uploadsWithAnAvatar();

    @Configuration
    @EnableWebMvc
    @Import(UploadsConfig.class)
    static class Web {
    }

    @DynamicPropertySource
    static void uploadDirectory(DynamicPropertyRegistry registry) {
        registry.add("app.upload-dir", UPLOADS::toString);
    }

    @AfterAll
    static void deleteUploads() throws IOException {
        Files.delete(UPLOADS.resolve(AVATAR));
        Files.delete(UPLOADS.resolve(AVATAR).getParent());
        Files.delete(UPLOADS);
    }

    /** The name of an upload holds a random UUID: a new picture is a new URL, so the clients never ask again. */
    @Test
    void anUploadIsKeptForAYearWithoutRevalidation(WebApplicationContext context) throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();

        mvc.perform(get("/uploads/" + AVATAR))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=31536000, public, immutable"));
    }

    private static Path uploadsWithAnAvatar() {
        try {
            Path root = Files.createTempDirectory("uploads");
            Path avatar = root.resolve(AVATAR);

            Files.createDirectories(avatar.getParent());
            Files.write(avatar, new byte[] {(byte) 0x89, 'P', 'N', 'G'});

            return root;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
