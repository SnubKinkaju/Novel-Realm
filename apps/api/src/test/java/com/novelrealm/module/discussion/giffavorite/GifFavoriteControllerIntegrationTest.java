package com.novelrealm.module.discussion.giffavorite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.PostgresContainerConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class GifFavoriteControllerIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.shared();
    private static final String FAVORITES = "/api/me/gif-favorites";

    @Autowired private JdbcClient jdbc;
    @Autowired private MockMvc mvc;

    private final List<Long> users = new ArrayList<>();
    private String alice;
    private String bob;

    @BeforeEach
    void prepare() {
        alice = member("Alice");
        bob = member("Bob");
    }

    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM users WHERE id IN (:ids)").param("ids", users).update();
    }

    @Test
    void favouritesListTheMostRecentFirstAndAddingOneAgainKeepsItsPlace() throws Exception {
        call(alice, put("cat"), 200);
        call(alice, put("dog"), 200);
        JsonNode again = call(alice, put("cat"), 200);

        JsonNode favorites = call(alice, get(), 200);

        assertThat(ids(favorites)).containsExactly("dog", "cat");
        assertThat(again.get("previewUrl").asString()).isEqualTo("https://static.klipy.com/cat.jpg");
        assertThat(favorites.at("/1/width").asInt()).isEqualTo(220);
        assertThat(favorites.at("/1/title").isNull()).isTrue();
    }

    @Test
    void removingAFavouriteTwiceAnswersNoContentBothTimes() throws Exception {
        call(alice, put("cat"), 200);

        call(alice, request(HttpMethod.DELETE, FAVORITES + "/cat"), 204);
        call(alice, request(HttpMethod.DELETE, FAVORITES + "/cat"), 204);

        assertThat(call(alice, get(), 200).size()).isZero();
    }

    @Test
    void aMemberSeesNoneOfTheFavouritesOfAnother() throws Exception {
        call(alice, put("cat"), 200);

        assertThat(call(bob, get(), 200).size()).isZero();
        call(bob, request(HttpMethod.DELETE, FAVORITES + "/cat"), 204);
        assertThat(ids(call(alice, get(), 200))).containsExactly("cat");
    }

    @Test
    void aUrlOutsideTheProviderOrAnIdThatIsNotThePathsIsRefused() throws Exception {
        call(alice, body(request(HttpMethod.PUT, FAVORITES + "/cat"),
                gif("cat", "https://evil.example/cat.gif")), 400);
        call(alice, body(request(HttpMethod.PUT, FAVORITES + "/dog"), gif("cat")), 400);

        assertThat(call(alice, get(), 200).size()).isZero();
    }

    @Test
    void aFavouritePastTheCapIsRefusedWithAConflictWhileAnUpdateStillPasses() throws Exception {
        seed(alice, GifFavoriteService.MAX_FAVORITES);

        JsonNode refused = call(alice, put("one-too-many"), 409);

        assertThat(refused.at("/code").asString()).isEqualTo("GIF_FAVORITE_LIMIT");
        assertThat(refused.at("/args/max").asString()).isEqualTo("200");
        call(alice, put("seed-0"), 200);
        assertThat(call(alice, get(), 200).size()).isEqualTo(GifFavoriteService.MAX_FAVORITES);
    }

    @Test
    void anImportKeepsItsOrderAndSendingItAgainChangesNothing() throws Exception {
        call(alice, put("owl"), 200);
        String list = "{\"gifs\": [" + gif("cat") + "," + gif("owl") + "," + gif("dog") + "]}";

        JsonNode imported = call(alice, body(request(HttpMethod.POST, FAVORITES + "/import"), list), 200);
        JsonNode again = call(alice, body(request(HttpMethod.POST, FAVORITES + "/import"), list), 200);

        assertThat(ids(imported)).containsExactly("cat", "dog", "owl");
        assertThat(ids(again)).containsExactly("cat", "dog", "owl");
    }

    @Test
    void anImportThatWouldPassTheCapIsRefusedWhole() throws Exception {
        seed(alice, GifFavoriteService.MAX_FAVORITES - 1);
        String list = "{\"gifs\": [" + gif("cat") + "," + gif("dog") + "]}";

        call(alice, body(request(HttpMethod.POST, FAVORITES + "/import"), list), 409);

        assertThat(ids(call(alice, get(), 200))).doesNotContain("cat", "dog");
    }

    @Test
    void anAnonymousCallIsUnauthorized() throws Exception {
        mvc.perform(get()).andExpect(status().isUnauthorized());

        assertThat(jdbc.sql("SELECT count(*) FROM gif_favorite WHERE user_id IN (:ids)")
                .param("ids", users).query(Long.class).single()).isZero();
    }

    private void seed(String email, int count) {
        IntStream.range(0, count).forEach(index -> jdbc.sql("""
                INSERT INTO gif_favorite (user_id, gif_id, url, preview_url, width, height)
                SELECT id, ?, 'https://static.klipy.com/s.gif', 'https://static.klipy.com/s.jpg', 1, 1
                FROM users WHERE email = ?
                """).params("seed-" + index, email).update());
    }

    private String member(String name) {
        String pseudo = name + UUID.randomUUID().toString().substring(0, 8);
        String email = pseudo + "@example.test";
        long id = jdbc.sql("INSERT INTO users(pseudo, email, created_at, updated_at) VALUES (?, ?, now(), now()) RETURNING id")
                .params(pseudo, email).query(Long.class).single();
        users.add(id);

        return email;
    }

    private static MockHttpServletRequestBuilder get() {
        return request(HttpMethod.GET, FAVORITES);
    }

    private static MockHttpServletRequestBuilder put(String id) {
        return body(request(HttpMethod.PUT, FAVORITES + "/" + id), gif(id));
    }

    private static MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder builder, String json) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private static String gif(String id) {
        return gif(id, "https://static.klipy.com/" + id + ".gif");
    }

    private static String gif(String id, String url) {
        return """
                {"id": "%s", "url": "%s", "previewUrl": "https://static.klipy.com/%s.jpg", "width": 220, "height": 124}
                """.formatted(id, url, id);
    }

    private static List<String> ids(JsonNode favorites) {
        List<String> ids = new ArrayList<>();

        favorites.forEach(favorite -> ids.add(favorite.get("id").asString()));

        return ids;
    }

    private JsonNode call(String email, MockHttpServletRequestBuilder builder, int expected) throws Exception {
        String response = mvc.perform(builder.with(user(email)))
                .andExpect(status().is(expected)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        return response.isEmpty() ? JSON.nullNode() : JSON.readTree(response);
    }
}
