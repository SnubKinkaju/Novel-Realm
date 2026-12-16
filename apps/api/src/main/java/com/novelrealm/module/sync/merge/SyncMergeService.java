package com.novelrealm.module.sync.merge;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.ToLongFunction;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import com.novelrealm.module.sync.exchange.SyncRequest.SyncFavorite;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncReading;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncGroup;

/**
 * The conflict rules of the sync. A group holds a value and the stamp of its last change; a group never set has no
 * value and stamp 0, and never wins. The later stamp wins; an equal stamp with an equal value changes nothing, and with
 * another value falls to the device whose id is the greater in its lowercase text form, so that every device and the
 * server decide alike. That device is the one whose change of the same group won last, kept group by group: a change of
 * another group of the row never decides the tie. The server applies these rules; the device then takes what the
 * server answers.
 */
@Service
public class SyncMergeService {

    /** How far ahead of the server's clock a stamp may be before the server lowers it to its clock. */
    public static final long CLOCK_TOLERANCE_MILLIS = 120_000L;

    /**
     * The group that wins between the one stored and the one a device sends.
     *
     * @param at the stamp of a group
     */
    public <G> @Nullable G winner(@Nullable G stored, @Nullable G incoming, ToLongFunction<G> at, Tie tie) {
        return incomingWins(stored, incoming, at, tie) ? incoming : stored;
    }

    /**
     * Whether the group a device sends replaces the one stored: never when it holds the same value.
     *
     * @param at the stamp of a group
     */
    public <G> boolean incomingWins(@Nullable G stored, @Nullable G incoming, ToLongFunction<G> at, Tie tie) {
        if (incoming == null || at.applyAsLong(incoming) <= 0) {
            return false;
        }

        long storedAt = stored == null ? 0 : at.applyAsLong(stored);
        long incomingAt = at.applyAsLong(incoming);

        if (incomingAt != storedAt) {
            return incomingAt > storedAt;
        }

        return !incoming.equals(stored) && tie.incomingWins();
    }

    /**
     * Whether the novel is in the library: the latest change wins, and when the winner and the loser both hold it in
     * the library, it keeps the earlier of their entry dates.
     */
    public @Nullable SyncFavorite favorite(@Nullable SyncFavorite stored, @Nullable SyncFavorite incoming, Tie tie) {
        boolean incomingWon = incomingWins(stored, incoming, SyncFavorite::at, tie);
        SyncFavorite won = incomingWon ? incoming : stored;
        SyncFavorite lost = incomingWon ? stored : incoming;

        if (won == null || lost == null || won.addedAt() == null || lost.addedAt() == null) {
            return won;
        }

        return new SyncFavorite(Math.min(won.addedAt(), lost.addedAt()), won.at());
    }

    /**
     * When the chapter was last read. A reading stamped at or before the latest clear of the history that covers it
     * is a cleared reading, stamped with that clear, which a device that pushes an old reading late cannot bring back.
     *
     * @param clearedAt the stamp of the latest clear that covers the chapter, 0 when none does
     */
    public @Nullable SyncReading reading(
            @Nullable SyncReading stored, @Nullable SyncReading incoming, Tie tie, long clearedAt) {
        return winner(stored, cleared(incoming, clearedAt), SyncReading::at, tie);
    }

    private static @Nullable SyncReading cleared(@Nullable SyncReading incoming, long clearedAt) {
        return incoming == null || incoming.readAt() == null || incoming.at() > clearedAt
                ? incoming
                : new SyncReading(null, Math.max(incoming.at(), clearedAt));
    }

    /** The stamp the server keeps: one further ahead than its clock and the tolerance is lowered to its clock. */
    public long clamped(long at, long serverNow) {
        return at > serverNow + CLOCK_TOLERANCE_MILLIS ? serverNow : at;
    }

    /** The merge of the groups of one row a device sends, against the devices that set the groups stored. */
    public RowMerge row(Scope scope, Authors stored) {
        return new RowMerge(scope.deviceId(), stored);
    }

    /**
     * The device whose change of each group of a row won last. A group no known device set has none, and an equal
     * stamp against it goes to the value sent.
     */
    public record Authors(Map<SyncGroup, UUID> byGroup) {

        public static final Authors NONE = new Authors(Map.of());

        public Authors {
            byGroup = Map.copyOf(byGroup);
        }

        public @Nullable UUID of(SyncGroup group) {
            return byGroup.get(group);
        }

        /** These authors with {@code device} as that of {@code group}; a null device leaves them as they are. */
        public Authors and(SyncGroup group, @Nullable UUID device) {
            if (device == null) {
                return this;
            }

            Map<SyncGroup, UUID> changed = new EnumMap<>(SyncGroup.class);
            changed.putAll(byGroup);
            changed.put(group, device);

            return new Authors(changed);
        }
    }

    /**
     * The groups of one row merged one by one: each group's tie falls to the device that set that group, and a group
     * the value sent wins takes the sending device as its author.
     */
    public final class RowMerge {

        private final UUID device;
        private Authors authors;

        private RowMerge(UUID device, Authors stored) {
            this.device = device;
            this.authors = stored;
        }

        /** The group that wins between the one stored and the one sent. */
        public <G> @Nullable G winner(SyncGroup group, @Nullable G stored, @Nullable G incoming, ToLongFunction<G> at) {
            if (!incomingWins(stored, incoming, at, tieOf(group))) {
                return stored;
            }

            authors = authors.and(group, device);

            return incoming;
        }

        /** Whether the novel is in the library, by {@link SyncMergeService#favorite}. */
        public @Nullable SyncFavorite favorite(@Nullable SyncFavorite stored, @Nullable SyncFavorite incoming) {
            Tie tie = tieOf(SyncGroup.FAVORITE);

            if (incomingWins(stored, incoming, SyncFavorite::at, tie)) {
                authors = authors.and(SyncGroup.FAVORITE, device);
            }

            return SyncMergeService.this.favorite(stored, incoming, tie);
        }

        /** When the chapter was last read, by {@link SyncMergeService#reading}. */
        public @Nullable SyncReading reading(@Nullable SyncReading stored, @Nullable SyncReading incoming,
                long clearedAt) {
            return winner(SyncGroup.HISTORY, stored, cleared(incoming, clearedAt), SyncReading::at);
        }

        /** The authors of the row's groups once merged. */
        public Authors authors() {
            return authors;
        }

        private Tie tieOf(SyncGroup group) {
            return new Tie(authors.of(group), device);
        }
    }

    /**
     * Who decides an equal stamp between two values.
     *
     * @param storedBy   the device whose change the server holds, null when none is known
     * @param incomingBy the device that sends the other value
     */
    public record Tie(@Nullable UUID storedBy, UUID incomingBy) {

        public boolean incomingWins() {
            return storedBy == null || textOf(incomingBy).compareTo(textOf(storedBy)) > 0;
        }

        private static String textOf(UUID device) {
            return Objects.toString(device).toLowerCase(Locale.ROOT);
        }
    }

    /**
     * The member whose batch applies, the device that sent it, and the seqs it gives the rows it changes: one each,
     * after the last the member's rows hold, so that a device that pulled up to a seq has seen every row before it.
     */
    public static final class Scope {

        private final long userId;
        private final UUID deviceId;
        private long lastSeq;
        private boolean changedUnnamedRows;

        public Scope(long userId, UUID deviceId, long lastSeq) {
            this.userId = userId;
            this.deviceId = deviceId;
            this.lastSeq = lastSeq;
        }

        public long userId() {
            return userId;
        }

        public UUID deviceId() {
            return deviceId;
        }

        public long lastSeq() {
            return lastSeq;
        }

        public long nextSeq() {
            return ++lastSeq;
        }

        /**
         * Takes the seqs a statement gave rows the batch did not name, one each after the last: the readings a clear
         * of the history cleared, the memberships a merge of categories moved.
         */
        public void skipSeqs(long count) {
            lastSeq += count;

            if (count > 0) {
                changedUnnamedRows = true;
            }
        }

        /** Records that the batch changed a row it did not name, such as a category merged into another. */
        public void changedUnnamedRow() {
            changedUnnamedRows = true;
        }

        /**
         * Whether the batch changed rows it did not name. The echo carries only the rows it named, so its device pulls
         * the batch's seqs again rather than skipping them.
         */
        public boolean changedUnnamedRows() {
            return changedUnnamedRows;
        }

        /** Who decides an equal stamp between the value this device sends and one another device set. */
        public Tie tieWith(@Nullable UUID storedBy) {
            return new Tie(storedBy, deviceId);
        }
    }
}
