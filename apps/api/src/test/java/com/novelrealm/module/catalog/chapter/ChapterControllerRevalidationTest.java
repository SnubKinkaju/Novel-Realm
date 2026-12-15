package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.novelrealm.PostgresContainerConfiguration;

/**
 * The chapter list of a novel through the whole server, as a novel page asks for it: the list, then the resume point,
 * then the list again by its ETag when the page opens a second time. The database reads the list once, and the list of
 * the novel's edition comes from the same read.
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class ChapterControllerRevalidationTest {

    private static final int CHAPTERS = 30;

    @Autowired private MockMvc mvc;
    @Autowired private JdbcClient jdbc;
    @Autowired private EntityManagerFactory entityManagerFactory;

    private String email;
    private long novelId;
    private long editionId;

    @BeforeEach
    void publishANovel() {
        email = "index-" + UUID.randomUUID() + "@example.test";
        jdbc.sql("INSERT INTO users(pseudo, email, password, created_at, updated_at) VALUES (?, ?, 'x', now(), now())")
                .params(email.substring(0, 20), email).update();
        novelId = jdbc.sql("""
                INSERT INTO novels(title, author, description, status, created_at, updated_at)
                VALUES ('Saga', 'Writer', '', 'ONGOING', now(), now()) RETURNING id
                """).query(Long.class).single();
        editionId = jdbc.sql("""
                INSERT INTO novel_editions(novel_id, source, address, language)
                VALUES (?, 'legacy', 'saga-' || ?, 'en') RETURNING id
                """).params(novelId, novelId).query(Long.class).single();
        jdbc.sql("""
                INSERT INTO chapters(novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                SELECT ?, ?, n, 'Chapter ' || n, 'Text', now(), now() FROM generate_series(1, ?) n
                """).params(novelId, editionId, CHAPTERS).update();
    }

    @AfterEach
    void removeTheNovel() {
        jdbc.sql("DELETE FROM novels WHERE id = ?").param(novelId).update();
        jdbc.sql("DELETE FROM users WHERE email = ?").param(email).update();
    }

    @Test
    void aNovelPageReadsTheListOnceAndARevalidationAnswers304WithoutABody() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        long before = listReads(statistics);

        MockHttpServletResponse list = call(get("/api/chapters/novel/{novelId}", novelId));
        MockHttpServletResponse resume = call(get("/api/progress/novels/{novelId}/resume", novelId));
        String tag = Objects.requireNonNull(list.getHeader(HttpHeaders.ETAG));
        MockHttpServletResponse again = call(get("/api/chapters/novel/{novelId}", novelId)
                .header(HttpHeaders.IF_NONE_MATCH, tag));

        assertThat(list.getStatus()).isEqualTo(200);
        assertThat(list.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("max-age=0, private");
        assertThat(resume.getStatus()).isEqualTo(200);
        assertThat(again.getStatus()).isEqualTo(304);
        assertThat(again.getContentLength()).isZero();
        assertThat(again.getHeader(HttpHeaders.ETAG)).isEqualTo(tag);
        assertThat(listReads(statistics) - before).isEqualTo(1);
    }

    @Test
    void theListOfAnEditionIsTheListOfItsNovelAndAnswers304ByItsTag() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        long before = listReads(statistics);

        MockHttpServletResponse novelList = call(get("/api/chapters/novel/{novelId}", novelId));
        MockHttpServletResponse editionList = call(get("/api/editions/{editionId}/chapters", editionId));
        String tag = Objects.requireNonNull(editionList.getHeader(HttpHeaders.ETAG));
        MockHttpServletResponse again = call(get("/api/editions/{editionId}/chapters", editionId)
                .header(HttpHeaders.IF_NONE_MATCH, tag));

        assertThat(editionList.getStatus()).isEqualTo(200);
        assertThat(editionList.getContentAsString()).isEqualTo(novelList.getContentAsString());
        assertThat(editionList.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("max-age=0, private");
        assertThat(again.getStatus()).isEqualTo(304);
        assertThat(listReads(statistics) - before).isEqualTo(1);
    }

    private MockHttpServletResponse call(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user(email))).andReturn().getResponse();
    }

    /** The executions of the query that lists the chapters of a novel without their text. */
    private static long listReads(Statistics statistics) {
        return Arrays.stream(statistics.getQueries()).filter(query -> query.contains("ChapterResponse("))
                .mapToLong(query -> statistics.getQueryStatistics(query).getExecutionCount()).sum();
    }
}
