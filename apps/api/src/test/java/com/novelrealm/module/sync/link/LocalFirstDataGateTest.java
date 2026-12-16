package com.novelrealm.module.sync.link;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLWarning;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.PostgresContainerConfiguration;

/**
 * The switch to the members' own rows, 2026-12-16_26_local_first.sql, played on a database of its own built from
 * db/init, with the old shape of what the script changes and drops put back: Chikari chapters get their address, the
 * editions of a language variant join their family, each member's library, categories, marks and preferences are
 * copied once, nothing of the community is lost, or can be lost afterwards, and the old tables and columns go, which
 * leaves the schema of db/init. The concurrent builds of the indexes at its end are psql's alone, and db/init holds
 * their indexes already.
 */
@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class LocalFirstDataGateTest {

    private static final Path SCHEMA = Path.of("../../db/init/01_init.sql");
    private static final Path SCRIPT = Path.of("../../db/migrations/2026-12-16_26_local_first.sql");
    private static final Path INDEX = Path.of("../../extensions/index.json");
    private static final String FAMILY_VALUES = "JOIN (VALUES ('";
    private static final String FAMILY_ALIAS = "AS f(variant, family)";
    private static final Pattern FAMILY_PAIR = Pattern.compile("\\('([a-z0-9-]+)', '([a-z0-9-]+)'\\)");
    private static final String CONCURRENT_PART = "\nSET lock_timeout = '5s';\n";
    private static final String TEMPLATE = "local_first_template";

    // What the script finds before it ran: the reading tables and the columns it drops, as db/init declared them
    // before, shared shelves on the old categories, the NEW_CHAPTER notifications, and a comment that goes with its
    // chapter.
    private static final String OLD_SHAPE = """
            ALTER TABLE users ADD COLUMN preferences TEXT, ADD COLUMN auto_library_update BOOLEAN NOT NULL DEFAULT FALSE;
            ALTER TABLE push_device ADD COLUMN chapters_enabled BOOLEAN NOT NULL DEFAULT TRUE;
            ALTER TABLE novels ADD COLUMN slug VARCHAR(255) UNIQUE, ADD COLUMN description TEXT NOT NULL,
                ADD COLUMN status VARCHAR(20) NOT NULL CHECK (status IN ('ONGOING', 'COMPLETED')),
                ADD COLUMN is_featured BOOLEAN NOT NULL DEFAULT FALSE, ADD COLUMN is_nsfw BOOLEAN NOT NULL DEFAULT FALSE,
                ADD COLUMN source VARCHAR(32), ADD COLUMN source_id BIGINT, ADD COLUMN source_slug VARCHAR(255),
                ADD COLUMN source_chapter_count INT, ADD COLUMN source_latest_number NUMERIC(10,2),
                ADD COLUMN source_last_chapter_at TIMESTAMPTZ, ADD COLUMN last_synced_at TIMESTAMPTZ;
            CREATE UNIQUE INDEX novels_source_id_uq ON novels (source, source_id) WHERE source IS NOT NULL;
            ALTER TABLE novel_editions ADD COLUMN chapter_count INT, ADD COLUMN latest_number NUMERIC(10,2),
                ADD COLUMN last_chapter_at TIMESTAMPTZ, ADD COLUMN last_checked_at TIMESTAMPTZ,
                ADD COLUMN pending_sheet_change VARCHAR(64),
                ADD COLUMN pending_sheet_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
                ADD COLUMN reported_check_at TIMESTAMPTZ,
                ADD COLUMN reported_check_by BIGINT REFERENCES users(id) ON DELETE SET NULL;
            ALTER TABLE chapters ADD COLUMN content TEXT NOT NULL, ADD COLUMN locked BOOLEAN NOT NULL DEFAULT FALSE,
                ADD COLUMN updated_at TIMESTAMP NOT NULL,
                ADD COLUMN unconfirmed_by BIGINT REFERENCES users(id) ON DELETE CASCADE,
                ALTER COLUMN address DROP NOT NULL;
            DROP INDEX idx_chapters_novel;
            CREATE INDEX idx_chapters_novel_number ON chapters (novel_id, chapter_number);
            CREATE INDEX idx_chapters_unconfirmed ON chapters (unconfirmed_by) WHERE unconfirmed_by IS NOT NULL;
            CREATE TABLE genres (id BIGSERIAL PRIMARY KEY, name VARCHAR(100) NOT NULL UNIQUE);
            CREATE TABLE novel_genre (
                novel_id BIGINT NOT NULL REFERENCES novels(id) ON DELETE CASCADE,
                genre_id BIGINT NOT NULL REFERENCES genres(id) ON DELETE CASCADE,
                PRIMARY KEY (novel_id, genre_id));
            CREATE TABLE library_entry (
                user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                novel_id BIGINT NOT NULL REFERENCES novels(id) ON DELETE CASCADE,
                edition_id BIGINT NOT NULL REFERENCES novel_editions(id),
                status VARCHAR(20) NOT NULL CHECK (status IN ('PLAN_TO_READ', 'READING', 'COMPLETED', 'PAUSED')),
                added_at TIMESTAMP NOT NULL,
                PRIMARY KEY (user_id, novel_id));
            CREATE SEQUENCE category_position_seq;
            CREATE TABLE categories (
                id BIGSERIAL PRIMARY KEY,
                user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                name VARCHAR(100) NOT NULL,
                position BIGINT NOT NULL DEFAULT nextval('category_position_seq'),
                UNIQUE (user_id, name),
                CONSTRAINT categories_user_id_id_uq UNIQUE (user_id, id),
                CONSTRAINT categories_position_nonnegative CHECK (position >= 0),
                CONSTRAINT categories_user_position_uq UNIQUE (user_id, position) DEFERRABLE INITIALLY IMMEDIATE);
            ALTER SEQUENCE category_position_seq OWNED BY categories.position;
            CREATE TABLE category_novel (
                category_id BIGINT NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
                novel_id BIGINT NOT NULL REFERENCES novels(id) ON DELETE CASCADE,
                user_id BIGINT NOT NULL,
                PRIMARY KEY (category_id, novel_id),
                CONSTRAINT category_novel_owner_fk FOREIGN KEY (user_id, category_id)
                    REFERENCES categories (user_id, id) ON DELETE CASCADE);
            CREATE FUNCTION fill_shelf_member_owner() RETURNS trigger LANGUAGE plpgsql AS $owner$
                BEGIN
                    SELECT c.user_id INTO NEW.user_id FROM categories c WHERE c.id = NEW.category_id;
                    RETURN NEW;
                END
                $owner$;
            CREATE TRIGGER category_novel_fill_owner BEFORE INSERT ON category_novel
                FOR EACH ROW WHEN (NEW.user_id IS NULL) EXECUTE FUNCTION fill_shelf_member_owner();
            CREATE TABLE library_shelf_preference (
                user_id bigint PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
                mode varchar(8) NOT NULL,
                category_id bigint,
                CONSTRAINT library_shelf_preference_mode_ck CHECK (
                    (mode = 'ASK' AND category_id IS NULL) OR (mode = 'CATEGORY' AND category_id IS NOT NULL)),
                CONSTRAINT library_shelf_preference_owner_fk FOREIGN KEY (user_id, category_id)
                    REFERENCES categories (user_id, id) ON DELETE CASCADE);
            CREATE TABLE chapter_progress (
                user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                chapter_id BIGINT NOT NULL REFERENCES chapters(id) ON DELETE CASCADE,
                is_read BOOLEAN NOT NULL DEFAULT FALSE,
                scroll_position INT NOT NULL DEFAULT 0,
                read_at TIMESTAMP NOT NULL,
                last_opened_at timestamptz,
                last_finished_at timestamptz,
                PRIMARY KEY (user_id, chapter_id));
            CREATE TABLE chapter_list_view (
                user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                novel_id bigint REFERENCES novels(id) ON DELETE CASCADE,
                read_filter varchar(16) CHECK (read_filter IN ('ALL', 'UNREAD', 'IN_PROGRESS', 'READ')),
                bookmarked_only boolean,
                sort_by varchar(12) CHECK (sort_by IN ('NUMBER', 'TITLE', 'ADDED_AT')),
                sort_direction varchar(4) CHECK (sort_direction IN ('ASC', 'DESC')),
                display_mode varchar(20) CHECK (display_mode IN ('TITLE_AND_NUMBER', 'NUMBER_ONLY')),
                CONSTRAINT chapter_list_view_scope_uq UNIQUE NULLS NOT DISTINCT (user_id, novel_id));
            CREATE TABLE chapter_favorite (
                user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                chapter_id BIGINT NOT NULL REFERENCES chapters(id) ON DELETE CASCADE,
                favorited_at TIMESTAMP NOT NULL,
                PRIMARY KEY (user_id, chapter_id));
            ALTER TABLE social_shared_shelf DROP CONSTRAINT social_shared_shelf_user_id_shelf_id_fkey,
                ADD CONSTRAINT social_shared_shelf_user_id_shelf_id_fkey FOREIGN KEY (user_id, shelf_id)
                REFERENCES categories (user_id, id) ON DELETE CASCADE;
            ALTER TABLE notification DROP CONSTRAINT notification_type_check,
                ADD CONSTRAINT notification_type_check
                CHECK (type IN ('NEW_CHAPTER', 'COMMENT_REPLY', 'MENTION', 'REACTION'));
            ALTER TABLE chapter_comment DROP CONSTRAINT chapter_comment_chapter_id_fkey,
                ADD CONSTRAINT chapter_comment_chapter_id_fkey FOREIGN KEY (chapter_id) REFERENCES chapters
                ON DELETE CASCADE;
            """;

    // A reader and a writer; a Chikari work whose chapters lack their address; a work of a site's family and the same
    // work stored under its French variant, which the writer commented, quoted, posted, reviewed and shared; a variant
    // edition alone at its address; a chapter of another site, given its address by hand before the run.
    private static final String FIXTURE = """
            INSERT INTO users (id, pseudo, email, created_at, updated_at, preferences) VALUES
                (1, 'reader', 'reader@data.test', now(), now(),
                 '{"themeMode": "DARK", "accent": null, "reader": {"fontSize": 18, "inTextComments": false}}'),
                (2, 'writer', 'writer@data.test', now(), now(), NULL);
            INSERT INTO novels (id, title, author, description, status, created_at, updated_at) VALUES
                (10, 'Saga', 'A', '', 'ONGOING', now(), now()),
                (20, 'Family', 'B', '', 'COMPLETED', now(), now()),
                (30, 'Variant', 'B', '', 'COMPLETED', now(), now()),
                (40, 'Lonely', '', '', 'ONGOING', now(), now()),
                (50, 'Other site', 'D', '', 'ONGOING', now(), now());
            INSERT INTO novel_editions (id, novel_id, source, address, language) VALUES
                (11, 10, 'chikari', '/novel/saga', 'fr'),
                (21, 20, 'archiveofourown', '/works/1', 'en'),
                (31, 30, 'archiveofourown-fr', '/works/1', 'fr'),
                (41, 40, 'wattpad-fr', '/story/2', 'fr'),
                (51, 50, 'qa', '/qa/1', 'en');
            INSERT INTO chapters (id, novel_id, edition_id, chapter_number, source_number, title, content, address,
                                  created_at, updated_at) VALUES
                (111, 10, 11, 1, NULL, 'One', '', NULL, now(), now()),
                (112, 10, 11, 2, NULL, 'Two', '', NULL, now(), now()),
                (211, 20, 21, 1, 1, 'One', '', '/works/1/chapters/1', now(), now()),
                (311, 30, 31, 1, 1, 'Un', '', '/works/1/chapters/1', now(), now()),
                (312, 30, 31, 2, 2, 'Deux', '', '/works/1/chapters/2', now(), now()),
                (411, 40, 41, 1, 1, 'Un', '', '/story/2/1', now(), now()),
                (511, 50, 51, 1, 1, 'Fixed', '', '/qa/1/1', now(), now());
            INSERT INTO chapter_comment (id, chapter_id, user_id, body, created_at, updated_at)
                VALUES (1, 311, 2, 'Comment', now(), now());
            INSERT INTO passage_annotation (id, chapter_id, user_id, block_index, text_hash, start_offset, end_offset,
                                            kind, quoted_text, created_at)
                VALUES (1, 311, 2, 0, 'hash', 0, 5, 'QUOTE', 'Quote', now());
            INSERT INTO social_post (author_id, kind, novel_id, chapter_id, body) VALUES (2, 'NOTE', 30, 311, 'Post');
            INSERT INTO review (user_id, novel_id, rating, created_at, updated_at) VALUES (2, 30, 5, now(), now());
            INSERT INTO dm_conversation (id, direct_low, direct_high) VALUES (1, 1, 2);
            INSERT INTO dm_member (conversation_id, user_id) VALUES (1, 1), (1, 2);
            INSERT INTO dm_message (conversation_id, sender_id, client_id, fingerprint, kind, novel_id, chapter_id,
                                    novel_title, chapter_number)
                VALUES (1, 2, gen_random_uuid(), repeat('a', 64), 'CHAPTER', 30, 311, 'Variant', 1);
            INSERT INTO notification (user_id, type, novel_id, chapter_id, created_at) VALUES
                (1, 'NEW_CHAPTER', 10, 112, now()),
                (1, 'COMMENT_REPLY', 30, 311, now());
            INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at) VALUES
                (1, 10, 11, 'READING', now()),
                (1, 30, 31, 'COMPLETED', now()),
                (1, 40, 41, 'PLAN_TO_READ', now());
            INSERT INTO categories (id, user_id, name, position) VALUES (7, 1, 'Favourites', 0);
            INSERT INTO category_novel (category_id, novel_id, user_id) VALUES (7, 10, 1), (7, 50, 1);
            INSERT INTO chapter_progress (user_id, chapter_id, is_read, read_at) VALUES
                (1, 111, true, now()), (1, 311, true, now()), (1, 312, false, now()), (1, 511, true, now());
            INSERT INTO chapter_favorite (user_id, chapter_id, favorited_at) VALUES (1, 112, now());
            INSERT INTO library_shelf_preference (user_id, mode, category_id) VALUES (1, 'CATEGORY', 7);
            INSERT INTO chapter_list_view (user_id, novel_id, sort_by, sort_direction) VALUES (1, NULL, 'NUMBER', 'ASC');
            INSERT INTO social_shared_shelf (user_id, shelf_id) VALUES (1, 7);
            """;

    // Every row the script writes or moves, so that a second run is seen to change none.
    private static final String FINGERPRINT = """
            SELECT concat_ws(' | ',
                (SELECT string_agg(concat_ws(',', source, address, title, favorite_at IS NOT NULL, status, chapter_flags,
                    edition_id, seq), ';' ORDER BY id) FROM member_novel),
                (SELECT string_agg(concat_ws(',', address, read, bookmark, chapter_id, seq), ';' ORDER BY id)
                    FROM member_chapter),
                (SELECT string_agg(concat_ws(',', uuid, name, position, seq), ';' ORDER BY id) FROM member_category),
                (SELECT string_agg(concat_ws(',', member_novel_id, category_id, seq), ';'
                    ORDER BY member_novel_id, category_id) FROM member_novel_category),
                (SELECT string_agg(concat_ws(',', key, value, seq), ';' ORDER BY user_id, key) FROM member_preference),
                (SELECT string_agg(concat_ws(',', user_id, last_seq), ';' ORDER BY user_id) FROM member_sync_state),
                (SELECT string_agg(concat_ws(',', id, edition_id, novel_id, address, chapter_number), ';' ORDER BY id)
                    FROM chapters),
                (SELECT string_agg(concat_ws(',', id, novel_id, source), ';' ORDER BY id) FROM novel_editions),
                (SELECT string_agg(concat_ws(',', user_id, shelf_id), ';') FROM social_shared_shelf),
                (SELECT count(*) FROM notification))
            """;

    private static boolean templateReady;

    @Autowired
    private Environment environment;

    private String database = "";
    private Connection connection;

    @BeforeEach
    void freshDatabase() throws Exception {
        prepareTemplate();
        database = "local_first_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        try (Connection admin = connect(null); Statement statement = admin.createStatement()) {
            statement.execute("CREATE DATABASE " + database + " TEMPLATE " + TEMPLATE);
        }

        connection = connect(database);
        execute(FIXTURE);
    }

    @AfterEach
    void dropDatabase() throws SQLException {
        connection.close();

        try (Connection admin = connect(null); Statement statement = admin.createStatement()) {
            statement.execute("DROP DATABASE IF EXISTS " + database);
        }
    }

    @Test
    void chikariChaptersTakeTheirAddressAndNoChapterIsLeftWithoutOne() throws Exception {
        List<String> notices = migrate();

        assertThat(texts("SELECT id || '=' || address FROM chapters WHERE edition_id = 11 ORDER BY id"))
                .containsExactly("111=/novel/saga/1", "112=/novel/saga/2");
        assertThat(notices).noneMatch(notice -> notice.startsWith("hand fix: chapter"));
        assertThat(texts("SELECT is_nullable FROM information_schema.columns WHERE table_name = 'chapters'"
                + " AND column_name = 'address'")).containsExactly("NO");
    }

    @Test
    void aChapterLeftWithoutAnAddressIsListedForAHandFixAndRefusesTheRun() throws Exception {
        execute("""
                INSERT INTO chapters (id, novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                VALUES (512, 50, 51, 2, 'Lost', '', now(), now());
                INSERT INTO chapter_progress (user_id, chapter_id, is_read, read_at) VALUES (1, 512, true, now());
                """);

        Refusal refusal = refusedMigration();

        assertThat(refusal.message()).contains("1 chapter(s) have no address");
        assertThat(refusal.notices()).filteredOn(notice -> notice.startsWith("hand fix: chapter"))
                .singleElement().asString().contains("chapter 512 (qa /qa/1", "0 community row(s), 1 mark(s)");
        assertThat(texts("SELECT count(*)::text FROM library_entry")).containsExactly("3");
    }

    @Test
    void anAnnotationWaitingForItsNeighboursOnAChapterWithTextRefusesTheDropOfTheText() throws Exception {
        execute("UPDATE chapters SET content = 'First paragraph' WHERE id = 211");

        Refusal refusal = refusedMigration();

        assertThat(refusal.message()).contains("1 annotation(s) on a chapter with text still wait for their neighbours");
        assertThat(texts("SELECT count(*)::text FROM chapters WHERE content <> ''")).containsExactly("1");
    }

    @Test
    void theOldTablesAndColumnsGoAndLeaveTheSchemaOfDbInit() throws Exception {
        migrate();

        assertThat(texts("""
                SELECT count(*)::text FROM unnest(ARRAY['library_entry', 'categories', 'category_novel',
                    'library_shelf_preference', 'chapter_progress', 'chapter_list_view', 'chapter_favorite', 'genres',
                    'novel_genre']) AS name
                WHERE to_regclass(name) IS NOT NULL
                """)).containsExactly("0");
        assertThat(texts("""
                SELECT table_name || '.' || column_name FROM information_schema.columns
                WHERE (table_name, column_name) IN (('users', 'preferences'), ('push_device', 'chapters_enabled'),
                    ('novels', 'status'), ('novels', 'slug'), ('novel_editions', 'chapter_count'),
                    ('chapters', 'content'), ('chapters', 'unconfirmed_by'), ('chapters', 'updated_at'))
                """)).isEmpty();
        assertThat(texts("SELECT indexname FROM pg_indexes WHERE tablename = 'chapters' AND indexname LIKE "
                + "'idx_chapters_novel%'")).containsExactly("idx_chapters_novel");
    }

    @Test
    void aVariantEditionAloneAtItsAddressIsRenamedAndOneItsFamilyHoldsIsFoldedWithWhatWasWrittenAboutIt()
            throws Exception {
        migrate();

        assertThat(texts("SELECT id || '=' || source FROM novel_editions WHERE id IN (21, 31, 41) ORDER BY id"))
                .containsExactly("21=archiveofourown", "41=wattpad");
        assertThat(texts("SELECT id::text FROM novels WHERE id IN (20, 30)")).containsExactly("20");
        assertThat(texts("""
                SELECT concat_ws(',', (SELECT chapter_id FROM chapter_comment), (SELECT chapter_id FROM passage_annotation),
                    (SELECT novel_id || '/' || chapter_id FROM social_post), (SELECT novel_id FROM review),
                    (SELECT novel_id || '/' || chapter_id FROM dm_message),
                    (SELECT novel_id || '/' || chapter_id FROM notification))
                """)).containsExactly("211,211,20/211,20,20/211,20/211");
        assertThat(texts("""
                SELECT concat_ws(',', edition_id, novel_id, chapter_number, listed_late::text) FROM chapters WHERE id = 312
                """)).containsExactly("21,20,2,true");
        assertThat(texts("SELECT kept_novel_id || '<' || absorbed_novel_id FROM work_merge")).containsExactly("20<30");
    }

    @Test
    void eachMemberKeepsTheirLibraryCategoriesMarksAndPreferencesAndTheCommunityKeepsEveryRow() throws Exception {
        List<String> notices = migrate();

        assertThat(notices).anySatisfy(notice -> assertThat(notice).startsWith("member 1: library 3 -> 3, "
                + "categories 1 -> 4, memberships 1 -> 4, read 3 -> 3, bookmarks 1 -> 1, marks without address 0, "
                + "memberships out of the library 1"));
        assertThat(notices).contains("table chapter_comment: 1 -> 1 (0 expected to go)",
                "table dm_message with a book: 1 -> 1 (0 expected to go)", "table notification: 1 -> 1 (0 expected to go)",
                "table review: 1 -> 1 (0 expected to go)", "table social_post: 1 -> 1 (0 expected to go)");
        assertThat(texts("SELECT source || address || ':' || status FROM member_novel WHERE favorite_at IS NOT NULL"
                + " ORDER BY address")).containsExactly("chikari/novel/saga:1", "wattpad/story/2:1",
                        "archiveofourown/works/1:2");
        assertThat(texts("SELECT name FROM member_category ORDER BY position"))
                .containsExactly("Favourites", "À lire", "En cours", "Terminé");
        assertThat(texts("""
                SELECT address || ':' || read || ':' || bookmark || ':' || coalesce(chapter_id::text, '-')
                FROM member_chapter ORDER BY address
                """)).containsExactly("/novel/saga/1:true:false:111", "/novel/saga/2:false:true:112",
                        "/qa/1/1:true:false:511", "/works/1/chapters/1:true:false:211",
                        "/works/1/chapters/2:false:false:312");
        String favourites = texts("SELECT md5('category:7')::uuid::text").getFirst();
        assertThat(texts("SELECT key || '=' || value::text FROM member_preference ORDER BY key")).containsExactly(
                "askCategory=false", "defaultCategory=\"" + favourites + "\"",
                "defaultChapterSort=256", "defaultChapterSortDirection=1", "inTextComments=false", "reader.fontSize=18",
                "themeMode=\"DARK\"");
        assertThat(texts("SELECT s.shelf_id = c.id FROM social_shared_shelf s JOIN member_category c ON c.uuid = "
                + "md5('category:7')::uuid")).containsExactly("t");
        assertThat(texts("SELECT last_seq::text FROM member_sync_state WHERE user_id = 1"))
                .containsExactly(texts("""
                        SELECT max(seq)::text FROM (SELECT seq FROM member_novel UNION ALL SELECT seq FROM member_chapter
                            UNION ALL SELECT seq FROM member_category UNION ALL SELECT seq FROM member_novel_category
                            UNION ALL SELECT seq FROM member_preference) AS rows
                        """).getFirst());
    }

    @Test
    void sharedShelvesWhoseNewIdsSwapWithTheirOldOnesAreRepointedWithoutACollision() throws Exception {
        execute("""
                SELECT setval(pg_get_serial_sequence('member_category', 'id'), 20, false);
                INSERT INTO categories (id, user_id, name, position) VALUES (21, 1, 'Later', 2), (22, 1, 'Sooner', 1);
                INSERT INTO social_shared_shelf (user_id, shelf_id) VALUES (1, 21), (1, 22);
                """);

        migrate();

        assertThat(texts("SELECT id::text FROM member_category WHERE name IN ('Later', 'Sooner') ORDER BY name"))
                .containsExactly("22", "21");
        assertThat(texts("""
                SELECT c.name FROM social_shared_shelf s
                JOIN member_category c ON c.user_id = s.user_id AND c.id = s.shelf_id
                WHERE c.uuid = md5('category:' || CASE c.name WHEN 'Later' THEN 21 WHEN 'Sooner' THEN 22 ELSE 7 END)::uuid
                ORDER BY c.name
                """)).containsExactly("Favourites", "Later", "Sooner");
    }

    @Test
    void theFamiliesTheScriptFoldsAreTheIdentitiesTheIndexGivesItsSites() throws Exception {
        Set<String> indexed = new TreeSet<>();

        for (JsonNode site : JsonMapper.shared().readTree(Files.readString(INDEX)).path("sites")) {
            if (site.hasNonNull("identity")) {
                indexed.add(site.path("key").asString() + "->" + site.path("identity").asString());
            }
        }

        String script = Files.readString(SCRIPT);
        String values = script.substring(script.indexOf(FAMILY_VALUES), script.indexOf(FAMILY_ALIAS));
        Set<String> folded = new TreeSet<>();
        Matcher pairs = FAMILY_PAIR.matcher(values);

        while (pairs.find()) {
            folded.add(pairs.group(1) + "->" + pairs.group(2));
        }

        assertThat(indexed).isNotEmpty();
        assertThat(folded).isEqualTo(indexed);
    }

    @Test
    void aSecondRunChangesNothing() throws Exception {
        migrate();
        List<String> first = texts(FINGERPRINT);

        migrate();

        assertThat(texts(FINGERPRINT)).isEqualTo(first);
    }

    @Test
    void aRowTheFoldMissesAbortsItAndLeavesEverythingAsItWas() throws Exception {
        execute("""
                CREATE TABLE missed (chapter_id bigint NOT NULL REFERENCES chapters ON DELETE RESTRICT);
                INSERT INTO missed VALUES (311);
                """);

        assertThatThrownBy(this::migrate).isInstanceOf(SQLException.class).hasMessageContaining("missed");
        rollback();

        assertThat(texts("SELECT count(*)::text FROM novel_editions WHERE id = 31")).containsExactly("1");
        assertThat(texts("SELECT count(*)::text FROM member_novel")).containsExactly("0");
    }

    @Test
    void aChapterSomeoneWroteAboutCanNoLongerBeDeleted() throws Exception {
        migrate();

        assertThatThrownBy(() -> execute("DELETE FROM chapters WHERE id = 211")).isInstanceOf(SQLException.class)
                .hasMessageContaining("foreign key constraint");
        execute("DELETE FROM passage_annotation; DELETE FROM social_post; DELETE FROM notification; DELETE FROM dm_message");
        assertThatThrownBy(() -> execute("DELETE FROM chapters WHERE id = 211")).isInstanceOf(SQLException.class)
                .hasMessageContaining("chapter_comment_chapter_id_fkey");
        assertThatThrownBy(() -> execute("DELETE FROM novels WHERE id = 20")).isInstanceOf(SQLException.class);
    }

    @Test
    void aMessageNamingAChapterThatDoesNotExistAbortsTheRun() throws Exception {
        execute("""
                INSERT INTO dm_message (conversation_id, sender_id, client_id, fingerprint, kind, novel_id, chapter_id,
                                        novel_title, chapter_number)
                VALUES (1, 2, gen_random_uuid(), repeat('b', 64), 'CHAPTER', 10, 999999, 'Saga', 9);
                """);

        assertThatThrownBy(this::migrate).isInstanceOf(SQLException.class)
                .hasMessageContaining("dm_message.chapter_id");
        rollback();
    }

    /** Plays the script, up to the concurrent builds psql alone runs, and answers the notices it raised, in order. */
    private List<String> migrate() throws IOException, SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(script());

            return notices(statement);
        }
    }

    /** Plays the script, which an exception stops, and answers its message and the notices raised before it. */
    private Refusal refusedMigration() throws IOException, SQLException {
        try (Statement statement = connection.createStatement()) {
            String script = script();
            SQLException failure = catchThrowableOfType(SQLException.class, () -> statement.execute(script));

            assertThat((Throwable) failure).isNotNull();
            List<String> notices = notices(statement);
            rollback();

            return new Refusal(String.valueOf(failure.getMessage()), notices);
        }
    }

    private static String script() throws IOException {
        String script = Files.readString(SCRIPT);

        return script.substring(0, script.lastIndexOf(CONCURRENT_PART));
    }

    private static List<String> notices(Statement statement) throws SQLException {
        List<String> notices = new ArrayList<>();

        for (SQLWarning warning = statement.getWarnings(); warning != null; warning = warning.getNextWarning()) {
            notices.add(warning.getMessage());
        }

        return notices;
    }

    private void rollback() throws SQLException {
        execute("ROLLBACK");
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private List<String> texts(String sql) throws SQLException {
        List<String> rows = new ArrayList<>();

        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                rows.add(result.getString(1));
            }
        }

        return rows;
    }

    /** The schema of db/init with the old shape put back, built once for every test of the class. */
    private void prepareTemplate() throws Exception {
        synchronized (LocalFirstDataGateTest.class) {
            if (templateReady) {
                return;
            }

            try (Connection admin = connect(null); Statement statement = admin.createStatement()) {
                statement.execute("DROP DATABASE IF EXISTS " + TEMPLATE);
                statement.execute("CREATE DATABASE " + TEMPLATE);
            }

            try (Connection template = connect(TEMPLATE); Statement statement = template.createStatement()) {
                statement.execute(Files.readString(SCHEMA));
                statement.execute(OLD_SHAPE);
            }

            templateReady = true;
        }
    }

    private record Refusal(String message, List<String> notices) {}

    private Connection connect(@Nullable String name) throws SQLException {
        String url = environment.getRequiredProperty("spring.datasource.url");

        if (name != null) {
            int slash = url.lastIndexOf('/');
            int query = url.indexOf('?', slash);
            url = url.substring(0, slash + 1) + name.toLowerCase(Locale.ROOT) + (query < 0 ? "" : url.substring(query));
        }

        return DriverManager.getConnection(url, environment.getRequiredProperty("spring.datasource.username"),
                environment.getRequiredProperty("spring.datasource.password"));
    }
}
