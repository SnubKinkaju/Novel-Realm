package com.novelrealm.module.sync.merge;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.StreamSupport;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.novelrealm.module.sync.exchange.SyncRequest.SyncFavorite;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncReading;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncText;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The conflict rules against the vectors the app tests too, in tools/fixtures/sync. */
class SyncMergeServiceTest {

    private static final Path VECTORS = Path.of("../../tools/fixtures/sync/sync-vectors.json");
    private static final JsonNode SHARED = JsonMapper.shared().readTree(VECTORS.toFile());

    private final SyncMergeService merge = new SyncMergeService();

    static List<JsonNode> vectors() {
        return StreamSupport.stream(SHARED.get("vectors").spliterator(), false).toList();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("vectors")
    void resolvesEachSharedVector(JsonNode vector) {
        String rule = vector.get("rule").asString();
        Object expected = switch (rule) {
            case "group" -> text(vector.get("expected"));
            case "favorite" -> favorite(vector.get("expected"));
            case "reading" -> reading(vector.get("expected"));
            case "clamp" -> vector.get("expected").asLong();
            default -> throw new AssertionError("Unknown rule " + rule);
        };

        assertThat(resolved(rule, vector)).as(vector.get("name").asString()).isEqualTo(expected);
    }

    @Test
    void theToleranceOfTheVectorsIsTheServers() {
        assertThat(SHARED.get("toleranceMillis").asLong()).isEqualTo(SyncMergeService.CLOCK_TOLERANCE_MILLIS);
        assertThat(vectors()).extracting(vector -> vector.get("rule").asString())
                .contains("group", "favorite", "reading", "clamp");
    }

    @Test
    void aScopeGivesEachChangeTheNextSeq() {
        SyncMergeService.Scope scope = new SyncMergeService.Scope(1, UUID.randomUUID(), 41);

        long first = scope.nextSeq();
        scope.skipSeqs(3);

        assertThat(first).isEqualTo(42);
        assertThat(scope.nextSeq()).isEqualTo(46);
    }

    private @Nullable Object resolved(String rule, JsonNode vector) {
        if ("clamp".equals(rule)) {
            return merge.clamped(vector.get("at").asLong(), vector.get("serverNow").asLong());
        }

        JsonNode stored = vector.get("stored");
        JsonNode incoming = vector.get("incoming");
        SyncMergeService.Tie tie = new SyncMergeService.Tie(device(stored), Objects.requireNonNull(device(incoming)));

        return switch (rule) {
            case "favorite" -> merge.favorite(favorite(stored), favorite(incoming), tie);
            case "reading" -> merge.reading(reading(stored), reading(incoming), tie, vector.get("clearedAt").asLong());
            default -> merge.winner(lowered(text(stored), vector), lowered(text(incoming), vector), SyncText::at, tie);
        };
    }

    /** The group as it reached the server, its stamp lowered when the vector gives the server's clock. */
    private @Nullable SyncText lowered(@Nullable SyncText group, JsonNode vector) {
        JsonNode serverNow = vector.get("serverNow");

        return group == null || serverNow == null ? group
                : new SyncText(group.value(), merge.clamped(group.at(), serverNow.asLong()));
    }

    private static @Nullable UUID device(@Nullable JsonNode group) {
        if (group == null || group.isNull() || group.get("by") == null || group.get("by").isNull()) {
            return null;
        }

        return UUID.fromString(SHARED.get("devices").get(group.get("by").asString()).asString());
    }

    private static @Nullable SyncText text(@Nullable JsonNode group) {
        return group == null || group.isNull() ? null
                : new SyncText(group.get("value").asString(), group.get("at").asLong());
    }

    private static @Nullable SyncFavorite favorite(@Nullable JsonNode group) {
        return group == null || group.isNull() ? null
                : new SyncFavorite(longOrNull(group.get("addedAt")), group.get("at").asLong());
    }

    private static @Nullable SyncReading reading(@Nullable JsonNode group) {
        return group == null || group.isNull() ? null
                : new SyncReading(longOrNull(group.get("readAt")), group.get("at").asLong());
    }

    private static @Nullable Long longOrNull(@Nullable JsonNode value) {
        return value == null || value.isNull() ? null : value.asLong();
    }
}
