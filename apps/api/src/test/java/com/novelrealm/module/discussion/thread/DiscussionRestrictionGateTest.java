package com.novelrealm.module.discussion.thread;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.edition.CatalogueRetentionGateTest.Works;
import com.novelrealm.module.passage.annotation.AnchorRequestTest.BlockHashes;

/**
 * What a block and a mute hide in the discussions of a chapter and of its passages, read and written through the API
 * on a real database: Alice blocks or mutes Bob, Carol stands by.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class DiscussionRestrictionGateTest {

    private static final JsonMapper JSON = JsonMapper.shared();
    private static final String FIRE = "🔥";
    /** The hash of the block the passages stand on, as the app sends it. */
    private static final String HASH = BlockHashes.of("The opening line");

    @Autowired private JdbcClient jdbc;
    @Autowired private MockMvc mvc;

    private final List<Long> users = new ArrayList<>();
    private Member alice;
    private Member bob;
    private Member carol;
    private long novel;
    private long chapter;
    private long aliceRoot;
    private long bobRoot;

    @BeforeEach
    void writeTheDiscussion() throws Exception {
        alice = member("Alice");
        bob = member("Bob");
        carol = member("Carol");
        novel = jdbc.sql("""
                WITH novel AS (
                    INSERT INTO novels(title, author, created_at, updated_at)
                    VALUES ('Book', 'Writer', now(), now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id
                """).query(Long.class).single();
        chapter = jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, created_at, address)
                SELECT novel_id, id, 1, 'Title', now(), '/c/1'
                FROM novel_editions WHERE novel_id = ? RETURNING id
                """).param(novel).query(Long.class).single();

        aliceRoot = comment(alice, null);
        bobRoot = comment(bob, null);
        comment(bob, aliceRoot);
        comment(carol, bobRoot);
        call(bob, "PUT", "/api/comments/" + aliceRoot + "/reactions", Map.of("emoji", FIRE), 200);
        call(bob, "PUT", "/api/comments/" + aliceRoot + "/vote", Map.of("value", 1), 200);
        passageComment(bob);
        call(bob, "PUT", "/api/chapters/" + chapter + "/passages/reactions",
                Map.of("blockIndex", 0, "textHash", HASH, "emoji", FIRE), 200);
    }

    @AfterEach
    void clean() {
        Works.remove(jdbc, List.of(novel));
        jdbc.sql("DELETE FROM users WHERE id IN (:ids)").param("ids", users).update();
    }

    @Test
    void aBlockHidesEachMembersMessagesFeedbackAndCountsFromTheOtherButNotFromABystander() throws Exception {
        call(alice, "PUT", "/api/me/blocks/" + bob.id(), null, 204);

        JsonNode aliceThreads = threads(alice);
        assertThat(rootIds(aliceThreads)).containsExactly(aliceRoot);
        assertThat(aliceThreads.at("/content/0/replies").size()).isZero();
        assertThat(aliceThreads.at("/content/0/likes").asLong()).isZero();
        assertThat(aliceThreads.at("/content/0/reactions").size()).isZero();
        assertThat(aliceThreads.get("totalElements").asLong()).isEqualTo(1);
        assertThat(count(alice)).isEqualTo(1);
        assertThat(call(alice, "GET", "/api/comments/" + aliceRoot + "/reactions", null, 200).size()).isZero();
        assertThat(call(alice, "GET", passage(), null, 200).size()).isZero();
        assertThat(call(alice, "GET", "/api/chapters/" + chapter + "/activity", null, 200).get("blocks").size()).isZero();

        JsonNode bobThreads = threads(bob);
        assertThat(rootIds(bobThreads)).containsExactly(bobRoot);
        assertThat(bobThreads.at("/content/0/replies").size()).isEqualTo(1);
        assertThat(count(bob)).isEqualTo(2);

        assertThat(rootIds(threads(carol))).containsExactly(bobRoot, aliceRoot);
        assertThat(count(carol)).isEqualTo(4);
        assertThat(call(carol, "GET", "/api/chapters/" + chapter + "/activity", null, 200).at("/blocks/0/commentCount")
                .asLong()).isEqualTo(1);
    }

    @Test
    void aBlockedMemberCanNeitherReplyNorReactNorVoteOnTheMessagesOfTheBlocker() throws Exception {
        call(alice, "PUT", "/api/me/blocks/" + bob.id(), null, 204);
        outlastTheFloodLimit();

        call(bob, "POST", "/api/chapters/" + chapter + "/comments", Map.of("body", "Again", "parentId", aliceRoot), 404);
        call(bob, "PUT", "/api/comments/" + aliceRoot + "/reactions", Map.of("emoji", "❤️"), 404);
        call(bob, "PUT", "/api/comments/" + aliceRoot + "/vote", Map.of("value", -1), 404);
        call(alice, "PUT", "/api/comments/" + bobRoot + "/vote", Map.of("value", 1), 404);
        call(carol, "PUT", "/api/comments/" + aliceRoot + "/vote", Map.of("value", 1), 200);
    }

    @Test
    void aMuteHidesTheMutedMemberFromTheMuterOnlyAndRestrictsNothing() throws Exception {
        call(alice, "PUT", "/api/me/mutes/" + bob.id(), null, 204);
        outlastTheFloodLimit();

        assertThat(rootIds(threads(alice))).containsExactly(aliceRoot);
        assertThat(rootIds(threads(bob))).containsExactly(bobRoot, aliceRoot);
        call(bob, "POST", "/api/chapters/" + chapter + "/comments", Map.of("body", "Still here", "parentId", aliceRoot), 201);
        assertThat(threads(alice).at("/content/0/replies").size()).isZero();
    }

    private long comment(Member author, @Nullable Long parentId) throws Exception {
        var body = parentId == null ? Map.of("body", "Message") : Map.of("body", "Reply", "parentId", parentId);
        long id = call(author, "POST", "/api/chapters/" + chapter + "/comments", body, 201).get("id").asLong();

        // Each author writes more than once here: the flood limit counts from the time of the last message.
        jdbc.sql("UPDATE chapter_comment SET created_at = created_at - interval '1 minute' WHERE id = ?").param(id).update();

        return id;
    }

    private void outlastTheFloodLimit() {
        jdbc.sql("UPDATE chapter_comment SET created_at = created_at - interval '1 minute' WHERE chapter_id = ?")
                .param(chapter).update();
    }

    private void passageComment(Member author) throws Exception {
        call(author, "POST", "/api/chapters/" + chapter + "/passages/comments",
                Map.of("blockIndex", 0, "textHash", HASH, "body", "Note"), 201);
    }

    private String passage() {
        return "/api/chapters/" + chapter + "/passages/0/comments?hash=" + HASH;
    }

    private JsonNode threads(Member reader) throws Exception {
        return call(reader, "GET", "/api/chapters/" + chapter + "/comments", null, 200);
    }

    private long count(Member reader) throws Exception {
        return call(reader, "GET", "/api/chapters/" + chapter + "/comments/count", null, 200).get("count").asLong();
    }

    private static List<Long> rootIds(JsonNode threads) {
        return StreamSupport.stream(threads.get("content").spliterator(), false).map(root -> root.get("id").asLong()).toList();
    }

    private JsonNode call(Member member, String method, String path, @Nullable Object body, int expected)
            throws Exception {
        var builder = request(HttpMethod.valueOf(method), path).with(user(member.email()));

        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsBytes(body));
        }

        String response = mvc.perform(builder).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        return response.isEmpty() ? JSON.nullNode() : JSON.readTree(response);
    }

    private Member member(String name) {
        String pseudo = name + UUID.randomUUID().toString().substring(0, 8);
        String email = pseudo + "@example.test";
        long id = jdbc.sql("INSERT INTO users(pseudo, email, created_at, updated_at) VALUES (?, ?, now(), now()) RETURNING id")
                .params(pseudo, email).query(Long.class).single();
        users.add(id);

        return new Member(id, email);
    }

    private record Member(long id, String email) {}
}
