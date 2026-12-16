package com.novelrealm.module.sync.pull;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * Where a device's pull stands, which it sends back as an opaque text. A first pull goes kind by kind up to the last
 * seq the member's rows held when it started, its snapshot; then the pull follows the changes past a seq. The id of
 * the last merge of works the device saw travels beside it.
 *
 * @param phase    the kind the pull reads
 * @param after    the last seq the device received in this phase
 * @param snapshot the last seq of the member's rows when the first pull started, which its phases read up to
 * @param mergeId  the last merge of works the device received
 */
public record SyncCursorId(Phase phase, long after, long snapshot, long mergeId) {

    private static final Pattern TEXT = Pattern.compile("([scni])\\.(\\d{1,18})\\.(\\d{1,18})\\.(\\d{1,18})");

    /** A first pull, from the member's rows as they stand. */
    static SyncCursorId start(long lastSeq, long lastMergeId) {
        return new SyncCursorId(Phase.SETTINGS, 0, lastSeq, lastMergeId);
    }

    /**
     * The cursor a device sent, a first pull when it sent none, or nothing when the server cannot follow it: a text it
     * did not write, or seqs past the member's last, which a restored server shows.
     */
    public static Optional<SyncCursorId> parse(@Nullable String text, long lastSeq, long lastMergeId) {
        if (text == null) {
            return Optional.of(start(lastSeq, lastMergeId));
        }

        Matcher parts = TEXT.matcher(text);

        if (!parts.matches()) {
            return Optional.empty();
        }

        SyncCursorId cursor = new SyncCursorId(Phase.of(parts.group(1)), Long.parseLong(parts.group(2)),
                Long.parseLong(parts.group(3)), Long.parseLong(parts.group(4)));
        boolean followable = cursor.after() <= lastSeq && cursor.snapshot() <= lastSeq
                && cursor.mergeId() <= lastMergeId
                && (cursor.phase() == Phase.CHANGES || cursor.after() <= cursor.snapshot());

        return followable ? Optional.of(cursor) : Optional.empty();
    }

    public String text() {
        return phase.letter + "." + after + "." + snapshot + "." + mergeId;
    }

    SyncCursorId next(Phase nextPhase, long nextAfter) {
        return new SyncCursorId(nextPhase, nextAfter, snapshot, mergeId);
    }

    SyncCursorId withMerge(long nextMergeId) {
        return new SyncCursorId(phase, after, snapshot, nextMergeId);
    }

    /** The kinds a pull reads, in their order. */
    public enum Phase {
        /** The categories, the clears of the history and the settings of a first pull. */
        SETTINGS("s"),
        /** The novels of a first pull, without their chapters. */
        NOVELS("n"),
        /** The chapters of a first pull. */
        CHAPTERS("c"),
        /** Every change past a seq, in the order of the changes. */
        CHANGES("i");

        private final String letter;

        Phase(String letter) {
            this.letter = letter;
        }

        static Phase of(String letter) {
            for (Phase phase : values()) {
                if (phase.letter.equals(letter)) {
                    return phase;
                }
            }

            throw new IllegalArgumentException(letter);
        }
    }
}
