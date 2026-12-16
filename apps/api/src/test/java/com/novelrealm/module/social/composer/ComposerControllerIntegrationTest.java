package com.novelrealm.module.social.composer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.edition.CatalogueRetentionGateTest.Works;
import com.novelrealm.module.sync.link.MemberReadingGateTest.MemberRows;

/** The suggestions of the composer, each book located at the edition of the chapter it names. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class ComposerControllerIntegrationTest {

    @Autowired private JdbcClient jdbc;
    @Autowired private MockMvc mvc;

    private long reader;
    private String email;
    private long novel;
    private long edition;
    private long chapter;

    @BeforeEach
    void readAChapter() {
        email = "composer" + UUID.randomUUID().toString().substring(0, 8) + "@example.test";
        reader = jdbc.sql("INSERT INTO users(pseudo, email, created_at, updated_at) VALUES (?, ?, now(), now()) RETURNING id")
                .params(email.substring(0, email.indexOf('@')), email).query(Long.class).single();
        novel = jdbc.sql("""
                INSERT INTO novels(title, author, created_at, updated_at)
                VALUES ('Book', 'Writer', now(), now()) RETURNING id
                """).query(Long.class).single();
        edition = jdbc.sql("""
                INSERT INTO novel_editions (novel_id, source, address, language) VALUES (?, 'royalroad', ?, 'en') RETURNING id
                """).params(novel, "/fiction/" + novel).query(Long.class).single();
        chapter = jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, address, created_at)
                VALUES (?, ?, 1, 'The duel', '/chapter/1', now()) RETURNING id
                """).params(novel, edition).query(Long.class).single();
        new MemberRows(jdbc).read(reader, chapter);
    }

    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM users WHERE id = ?").param(reader).update();
        Works.remove(jdbc, List.of(novel));
    }

    @Test
    void theSuggestionsLocateTheEditionOfTheirChapterAndTheChapter() throws Exception {
        jdbc.sql("""
                INSERT INTO passage_annotation(chapter_id, user_id, block_index, text_hash, start_offset, end_offset, kind,
                    quoted_text, created_at)
                VALUES (?, ?, 0, 'hash', 0, 5, 'QUOTE', 'A line', now())
                """).params(chapter, reader).update();

        JsonNode context = read("/api/social/composer");

        assertThat(context.at("/chapter/novelRef/editionId").asLong()).isEqualTo(edition);
        assertThat(context.at("/chapter/novelRef/address").asString()).isEqualTo("/fiction/" + novel);
        assertThat(context.at("/chapter/chapterRef/address").asString()).isEqualTo("/chapter/1");
        assertThat(context.at("/quote/novelRef/editionId").asLong()).isEqualTo(edition);
        assertThat(context.at("/quote/chapterRef/chapterId").asLong()).isEqualTo(chapter);
    }

    @Test
    void aNovelCompletedAtItsSiteIsSuggestedOnceItsLastChapterIsRead() throws Exception {
        assertThat(read("/api/social/composer").get("finished").isNull()).isTrue();

        new MemberRows(jdbc).library(reader, edition, Instant.now(), 2);
        JsonNode context = read("/api/social/composer");

        assertThat(context.at("/finished/novelId").asLong()).isEqualTo(novel);
        assertThat(context.at("/finished/novelRef/editionId").asLong()).isEqualTo(edition);
    }

    private JsonNode read(String path) throws Exception {
        String body = mvc.perform(get(path).with(user(email))).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        return JsonMapper.shared().readTree(body);
    }
}
