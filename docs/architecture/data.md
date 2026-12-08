# The data model

The API keeps everything it knows in one PostgreSQL 18 database, whose schema is written by hand in SQL under `db/`. This page describes how that schema is built and changed, which module of the API writes each of its 44 tables and the tables of each domain with their keys. The modules themselves are explained in [The API and its modules](api.md), and the reasons for a hand-written schema in [decision record 0006](../decisions/0006-write-the-schema-by-hand-with-replayable-migrations.md).

## Schema and migrations

`db/init/01_init.sql` creates the whole schema: the tables, their indexes and constraints, two named sequences, one trigger and the SQL functions described below. Compose mounts `db/init/` as the init folder of the `postgres` service, so PostgreSQL plays its files once, in alphabetical order, when it creates an empty data volume, and never again on an existing database. Hibernate creates and alters nothing: `spring.jpa.hibernate.ddl-auto` is `none` in `apps/api/src/main/resources/application.yml`, a setting the reviewer rule `backend-sql-reviewed` holds.

A database already in service changes through `db/migrations/`, one dated file per change, such as `2026-12-08_17_session_validity.sql`. Every migration can be played again on a database that already has it, so `mise db:migrate` plays all of them each time, in the order of their names, after the backup that `mise db:backup` takes, and only the missing ones take effect. The deployment plays them the same way: `tools/server/deploy.sh` runs the migrations of a release before it starts its images, and [Releases and deployment](../operations/deployment.md) says what a rollback does with them. The reviewer rules `backend-migrations-idempotent` and `backend-sql-semantics` judge a new migration.

A structural change therefore appears twice, as a new migration and in `db/init/01_init.sql`. `mise db:check-schema` builds one throwaway database from the init alone and another from the init followed by every migration, then compares their columns, indexes and constraints through the readable fingerprint that `db/schema_snapshot.sql` prints. It is a task you run by hand: no Weaver check and no CI job runs it. The Weaver check `change-scan` refuses an edit to a migration that existed before the task (rule `applied-migrations-frozen`) and lists every change of the schema for the owner (rule `schema-changes-flagged`).

## Tables by module

Each table is written by one module of the API, as the reviewer rule `backend-modules-and-libraries` asks. Another module may read a table in a query, as `social` reads `novel_genre` for the statistics of a member, and refers to its rows by id, but it never writes them. The ownership below was read from the entities of each module (`@Table`) and from its native `INSERT`, `UPDATE` and `DELETE` statements.

The following table gives the tables each module writes and the section of this page that draws them:

| Module | Tables it writes | Section |
|---|---|---|
| `account` | `users` | [Accounts and notifications](#accounts-and-notifications) |
| `activity` | none: it reads the comments of `discussion` and `passage` through their services | |
| `catalog` | `novels`, `chapters`, `genres`, `novel_genre` | [Catalogue](#catalogue) |
| `discussion` | `chapter_comment`, `comment_mention`, `comment_reaction`, `comment_vote`, `gif_favorite` | [Discussion and passages](#discussion-and-passages) |
| `ingestion` | none: it writes the catalogue through `CatalogImportService` of `catalog` | |
| `library` | `library_entry`, `categories`, `category_novel`, `library_shelf_preference` | [Library and reading](#library-and-reading) |
| `messaging` | `dm_settings`, `dm_conversation`, `dm_member`, `dm_message`, `dm_hidden`, `dm_reaction`, `dm_mention`, `dm_report` | [Messaging](#messaging) |
| `notification` | `notification`, `push_device`, `social_notice` | [Accounts and notifications](#accounts-and-notifications) |
| `passage` | `passage_annotation`, `quote_card` | [Discussion and passages](#discussion-and-passages) |
| `reading` | `chapter_progress`, `chapter_list_view`, `chapter_favorite` | [Library and reading](#library-and-reading) |
| `release` | none: it answers from its configuration with the release the server runs | |
| `review` | `review` | [Catalogue](#catalogue) |
| `social` | `social_post`, `social_media`, `social_hidden_post`, `social_post_receipt`, `social_reaction`, `social_reply`, `social_report`, `social_preference`, `social_shared_shelf`, `social_showcase`, `social_follow`, `social_restriction`, `social_suggestion_dismissal` | [Feed](#feed), [Members and follows](#members-and-follows) |

The diagrams below show keys and the columns that give a table its shape, not every column. A table of another domain appears as an empty box, and almost every table also names a member in `users`, so a diagram leaves out the links to `users` that would add nothing to its shape. A solid line is a foreign key; a dotted line is a reference the schema does not enforce, which the text beside the diagram explains.

## Catalogue

The catalogue is the local copy of the novels that the ingestion mirrors from their source, as [Novel ingestion](../features/ingestion.md) explains. A novel imported from a source carries its `source` and `source_id`, which are unique together and make an import idempotent, while `slug`, also unique, lets an import recognise a novel stored before its source was known and give it the source's identity rather than a duplicate. A chapter is numbered by `chapter_number`, unique within its novel, and keeps the number the source gives it in `source_number`. A review belongs here because it rates a novel: a member reviews a novel once, which a unique constraint on `user_id` and `novel_id` holds.

```mermaid
erDiagram
  accTitle: Tables of the catalogue
  accDescr: A novel has chapters and genres through novel_genre, and receives reviews, one per member.
  novels ||--o{ chapters : "has"
  novels ||--o{ novel_genre : "is tagged"
  genres ||--o{ novel_genre : "tags"
  novels ||--o{ review : "receives"
  users ||--o{ review : "writes"
  novels {
    bigint id PK
    varchar slug UK
    varchar source "chikari, null for a legacy novel"
    bigint source_id "unique with source"
    varchar status "ONGOING or COMPLETED"
  }
  chapters {
    bigint id PK
    bigint novel_id FK
    int chapter_number "unique within the novel"
    numeric source_number "the number at the source"
    boolean locked
  }
  genres {
    bigint id PK
    varchar name UK
  }
  novel_genre {
    bigint novel_id PK, FK
    bigint genre_id PK, FK
  }
  review {
    bigint id PK
    bigint user_id FK
    bigint novel_id FK
    smallint rating "1 to 5"
  }
```

## Library and reading

A library entry places a novel in a member's library with one of four reading statuses, and its key is the member and the novel. Shelves are the `categories` of a member, ordered by `position`, and `category_novel` holds the novels of each shelf. That table repeats the owner of the shelf in `user_id`, which the trigger `category_novel_fill_owner` fills, so that a composite foreign key to `categories (user_id, id)` keeps a member's novels on that member's shelves. No foreign key ties a shelf membership to a library entry: `library` deletes the memberships of a novel in the same transaction that removes it from the library. `library_shelf_preference` says where a novel goes when it joins the library: a row either asks for a shelf (`ASK`) or names a default one (`CATEGORY`), and without a row the novel joins no shelf.

```mermaid
erDiagram
  accTitle: Tables of the library
  accDescr: A member has library entries and shelves. A shelf holds novels through category_novel, and the shelf preference may name a default shelf.
  users ||--o{ library_entry : "keeps"
  novels ||--o{ library_entry : "is kept in"
  users ||--o{ categories : "owns"
  categories ||--o{ category_novel : "holds"
  novels ||--o{ category_novel : "sits on"
  users ||--o| library_shelf_preference : "chooses"
  categories |o--o{ library_shelf_preference : "is the default of"
  library_entry {
    bigint user_id PK, FK
    bigint novel_id PK, FK
    varchar status "PLAN_TO_READ, READING, PAUSED or COMPLETED"
  }
  categories {
    bigint id PK
    bigint user_id FK
    varchar name "unique per member"
    bigint position "unique per member"
  }
  category_novel {
    bigint category_id PK, FK
    bigint novel_id PK, FK
    bigint user_id FK "owner of the shelf, filled by a trigger"
  }
  library_shelf_preference {
    bigint user_id PK, FK
    varchar mode "ASK or CATEGORY"
    bigint category_id FK
  }
```

Reading is tracked by chapter. `chapter_progress` holds, for a member and a chapter, whether it is read, the position in it and when it was last opened and finished, which the history reads. `chapter_favorite` holds the chapters a member bookmarked. `chapter_list_view` keeps how a member sorts and filters the chapter list: a row without `novel_id` is the member's default, and a row with one overrides it for that novel. [Reading](../features/reading.md) explains how the app sends its progress.

```mermaid
erDiagram
  accTitle: Tables of reading
  accDescr: A member's progress and bookmarks are kept by chapter, and the chapter list view by novel or as a default.
  users ||--o{ chapter_progress : "reads"
  chapters ||--o{ chapter_progress : "is read in"
  users ||--o{ chapter_favorite : "bookmarks"
  chapters ||--o{ chapter_favorite : "is bookmarked in"
  users ||--o{ chapter_list_view : "arranges"
  novels |o--o{ chapter_list_view : "is arranged in"
  chapter_progress {
    bigint user_id PK, FK
    bigint chapter_id PK, FK
    boolean is_read
    int scroll_position
    timestamptz last_opened_at
  }
  chapter_favorite {
    bigint user_id PK, FK
    bigint chapter_id PK, FK
  }
  chapter_list_view {
    bigint user_id FK, UK
    bigint novel_id FK, UK "null for the default"
    varchar sort_by
  }
```

## Discussion and passages

Members write about a chapter in two places. `chapter_comment` holds the threads under a chapter, where `parent_id` names the comment answered. `passage_annotation` holds what is anchored to a passage of the text: reactions, comments and their replies, and quotes, distinguished by `kind`. A passage is found by the index of its block, a hash of the block's text and offsets within it, and a quote may run to `end_block_index`. [Reading](../features/reading.md) explains how an anchor survives a new ingestion of the chapter, and [decision record 0003](../decisions/0003-anchor-passages-by-block-index-and-text-hash.md) why it works that way. A quote can carry the card a member designed for it in `quote_card`.

Mentions, reactions and votes serve both kinds of comment. Their rows name the comment by `source_kind` (`CHAPTER_COMMENT` or `PASSAGE_COMMENT`) and `source_id`, without a foreign key, which the dotted lines show; a unique constraint keeps one reaction per emoji, one vote and one mention per member and comment. `gif_favorite` holds the GIFs a member keeps, by the identifier of the GIF provider.

The SQL function `spoiler_open(viewer, author, chapter, marked)` reads `chapter_progress` and the viewer's `spoiler_mode` to decide whether a viewer may see what a member wrote about a chapter; [The spoiler gate](../features/reading.md#the-spoiler-gate) explains where it applies and how.

```mermaid
erDiagram
  accTitle: Tables of the discussion and the passages
  accDescr: Chapter comments and passage annotations belong to a chapter and answer each other. Mentions, reactions and votes name either kind of comment. A quote may have a card.
  chapters ||--o{ chapter_comment : "is discussed in"
  chapter_comment |o--o{ chapter_comment : "is answered by"
  chapters ||--o{ passage_annotation : "is annotated in"
  passage_annotation |o--o{ passage_annotation : "is answered by"
  passage_annotation ||--o| quote_card : "is printed as"
  chapter_comment ||..o{ comment_reaction : "source"
  passage_annotation ||..o{ comment_reaction : "source"
  chapter_comment ||..o{ comment_vote : "source"
  passage_annotation ||..o{ comment_vote : "source"
  chapter_comment ||..o{ comment_mention : "source"
  passage_annotation ||..o{ comment_mention : "source"
  users ||--o{ gif_favorite : "keeps"
  chapter_comment {
    bigint id PK
    bigint chapter_id FK
    bigint user_id FK
    bigint parent_id FK
    boolean is_spoiler
  }
  passage_annotation {
    bigint id PK
    bigint chapter_id FK
    bigint user_id FK
    varchar kind "REACTION, COMMENT, HIGHLIGHT or QUOTE"
    int block_index
    varchar text_hash
    int end_block_index "last block of a quote"
    bigint parent_id FK
  }
  quote_card {
    bigint quote_id PK, FK
    text design
  }
  comment_reaction {
    varchar source_kind
    bigint source_id
    bigint user_id FK
    varchar emoji
  }
  comment_vote {
    varchar source_kind
    bigint source_id
    bigint user_id FK
    smallint value "-1 or 1"
  }
  comment_mention {
    varchar source_kind
    bigint source_id
    bigint mentioned_user_id FK
  }
  gif_favorite {
    bigint user_id PK, FK
    varchar gif_id PK
  }
```

## Feed

A post of the feed is a note, a quote or a review, its `kind`, and a check constraint ties each kind to its anchor: a quote post names its `passage_annotation` and chapter, a review post its `review`, and every post but a note names its novel. A quote or a review is posted once, which two partial unique indexes hold. Moderation hides a post by setting `hidden_at`, and a member hides a post from their own feed with `social_hidden_post`. The images of a post are uploaded before it exists, so `social_media.post_id` stays null until the post is published, and an hourly job purges the media nobody posted. `social_post_receipt` records the key of each publishing request, so that the app's outbox can send a post again without creating it twice. [The feed and members](../features/social.md) explains the feed itself.

```mermaid
erDiagram
  accTitle: Tables of the feed
  accDescr: A post is anchored to a novel, a chapter, a quote or a review. It has media, reactions, replies, receipts and reports, and members may hide it.
  users ||--o{ social_post : "writes"
  novels |o--o{ social_post : "anchors"
  chapters |o--o{ social_post : "anchors"
  passage_annotation |o--o| social_post : "is posted as"
  review |o--o| social_post : "is posted as"
  social_post |o--o{ social_media : "shows"
  social_post ||--o{ social_reaction : "receives"
  social_post ||--o{ social_reply : "receives"
  social_post ||--o{ social_hidden_post : "is hidden by"
  social_post |o--o{ social_post_receipt : "answers"
  social_post |o--o{ social_report : "is reported in"
  social_reply |o--o{ social_report : "is reported in"
  social_post {
    bigint id PK
    bigint author_id FK
    varchar kind "NOTE, QUOTE or REVIEW"
    bigint novel_id FK
    bigint chapter_id FK
    bigint quote_id FK, UK
    bigint review_id FK, UK
    timestamptz hidden_at "set by moderation"
  }
  social_media {
    bigint id PK
    bigint owner_id FK
    bigint post_id FK "null until published"
    smallint position
  }
  social_post_receipt {
    bigint author_id PK, FK
    varchar request_key PK
    bigint post_id FK
  }
  social_reaction {
    bigint post_id PK, FK
    bigint user_id PK, FK
  }
  social_reply {
    bigint id PK
    bigint post_id FK
    bigint author_id FK
  }
  social_hidden_post {
    bigint owner_id PK, FK
    bigint post_id PK, FK
  }
  social_report {
    bigint id PK
    bigint reporter_id FK
    bigint member_id FK
    varchar kind "MEMBER, POST or REPLY"
    timestamptz reviewed_at
  }
```

## Members and follows

What a member shows of themselves lives in `social_preference`: a private profile, a shared library, the comments and statistics shown, the accent, the pinned post and the `spoiler_mode` the spoiler gate reads. A member shares chosen shelves through `social_shared_shelf`, whose composite foreign key to `categories (user_id, id)` limits it to their own shelves, and shows up to three novels in `social_showcase`. A follow is `REQUESTED` while a private member has not accepted it and `FOLLOWING` after. `social_restriction` holds the blocks and mutes, and `social_suggestion_dismissal` the members a member no longer wants suggested.

Three SQL functions answer the questions of privacy from these tables. `social_blocked` says whether either member blocked the other, `social_hidden` adds the mutes and the member reports of the viewer, and `social_can_read` says whether a viewer may read a member: themselves, or a member not hidden whose profile is public or whom the viewer follows. [Security and privacy](security.md) explains how the modules use them.

```mermaid
erDiagram
  accTitle: Tables of the members and their follows
  accDescr: A member has preferences, shared shelves, a showcase of novels, follows, restrictions and dismissed suggestions.
  users ||--o| social_preference : "sets"
  social_post |o--o{ social_preference : "is pinned in"
  users ||--o{ social_shared_shelf : "shares"
  categories ||--o{ social_shared_shelf : "is shared in"
  users ||--o{ social_showcase : "shows"
  novels ||--o{ social_showcase : "is shown in"
  users ||--o{ social_follow : "follows"
  users ||--o{ social_follow : "is followed"
  users ||--o{ social_restriction : "restricts"
  users ||--o{ social_suggestion_dismissal : "dismisses"
  social_preference {
    bigint user_id PK, FK
    boolean private_profile
    boolean share_library
    varchar spoiler_mode "READING, ALWAYS or NEVER"
    bigint pinned_post_id FK
  }
  social_shared_shelf {
    bigint user_id PK, FK
    bigint shelf_id PK, FK
  }
  social_showcase {
    bigint user_id PK, FK
    smallint position PK "1 to 3"
    bigint novel_id FK
  }
  social_follow {
    bigint id PK
    bigint follower_id FK, UK
    bigint followed_id FK, UK
    varchar status "REQUESTED or FOLLOWING"
  }
  social_restriction {
    bigint owner_id PK, FK
    bigint member_id PK, FK
    varchar kind PK "BLOCK or MUTE"
  }
  social_suggestion_dismissal {
    bigint user_id PK, FK
    bigint member_id PK, FK
  }
```

## Messaging

A conversation is direct or a group, though the API opens direct ones only. A direct conversation names its two members in `direct_low` and `direct_high`, the lower id first, and a unique constraint on the pair keeps one conversation per two members. Each member has a row in `dm_member`, with its state (`REQUEST` for a recipient who does not follow the sender, until they accept), its pinned, muted and archived flags and the last message it read, received and saw. A message points at its sender through `dm_member`, so only a member of the conversation can write in it, and `client_id`, unique per sender, lets the app's outbox send a message again without doubling it.

A message that shares a novel, a chapter, a quote or a post keeps its ids without a foreign key and copies what it shows (the title, the chapter number, the cover, the quoted text), so that it stays readable when the shared item changes or goes. `dm_hidden` holds the messages a member removed from their own view, one by one or by deleting the conversation, and `dm_settings` who may write to a member and whether read receipts and push previews are on. [Direct messages](../features/messaging.md) explains the feature.

```mermaid
erDiagram
  accTitle: Tables of the direct messages
  accDescr: A conversation has members and messages. A message is sent by a member, may answer another and has reactions, mentions, hides and reports.
  users ||--o| dm_settings : "sets"
  users ||--o{ dm_member : "takes part as"
  dm_conversation ||--o{ dm_member : "has"
  dm_member ||--o{ dm_message : "sends"
  dm_message |o--o{ dm_message : "is answered by"
  dm_message ||--o{ dm_reaction : "receives"
  dm_message ||--o{ dm_mention : "mentions"
  dm_message ||--o{ dm_hidden : "is hidden by"
  dm_conversation ||--o{ dm_report : "is reported in"
  dm_message |o--o{ dm_report : "is reported in"
  dm_settings {
    bigint user_id PK, FK
    varchar audience "EVERYONE, FOLLOWING or NOBODY"
  }
  dm_conversation {
    bigint id PK
    varchar kind "DIRECT or GROUP"
    bigint direct_low FK, UK
    bigint direct_high FK, UK
  }
  dm_member {
    bigint conversation_id PK, FK
    bigint user_id PK, FK
    varchar state "ACTIVE, REQUEST or DECLINED"
    bigint read_id
  }
  dm_message {
    bigint id PK
    bigint conversation_id FK
    bigint sender_id FK
    uuid client_id UK "unique per sender"
    varchar kind "TEXT, GIF, NOVEL, CHAPTER, QUOTE or POST"
    bigint reply_to_id FK
  }
  dm_reaction {
    bigint message_id PK, FK
    bigint user_id PK, FK
  }
  dm_mention {
    bigint message_id PK, FK
    bigint user_id PK, FK
  }
  dm_hidden {
    bigint message_id PK, FK
    bigint user_id PK, FK
  }
  dm_report {
    bigint id PK
    bigint conversation_id FK
    bigint message_id FK
    timestamptz reviewed_at
  }
```

## Accounts and notifications

`users` holds the accounts. An email is unique without regard to case, through a unique index on `lower(email)`, and `provider` says whether the account signs in with a password or with Google, in which case `password` is null. `preferences` keeps, as JSON, the accent and the reader settings that both clients store with the account. `sessions_valid_from` is the moment before which a session token of the account is refused, which a password change moves; [Security and privacy](security.md) explains sessions. No column marks an administrator: the rights come from the `app.admin-emails` setting.

The bell reads two tables. `notification` holds replies, mentions, new chapters and reactions, and groups several reactions or chapters on one unread row through `event_count`. `social_notice` holds new followers, follow requests and accepted requests, once per follow and kind. Both draw their `seq` from the sequence `notification_seq`, which orders the two in one list and lets a client ask for what came after the last number it saw. `push_device` holds the push token of each phone with the kinds of notification it accepts. [Notifications](../features/notifications.md) explains the bell and the push.

```mermaid
erDiagram
  accTitle: Tables of the accounts and the notifications
  accDescr: A member receives notifications about novels and chapters and social notices about follows. A member also registers push devices.
  users ||--o{ notification : "receives"
  novels |o--o{ notification : "is the subject of"
  chapters |o--o{ notification : "is the subject of"
  users ||--o{ social_notice : "receives"
  social_follow ||--o{ social_notice : "is announced by"
  users ||--o{ push_device : "registers"
  users {
    bigint id PK
    varchar email UK "unique without regard to case"
    varchar pseudo
    varchar provider "LOCAL or GOOGLE"
    timestamptz sessions_valid_from
  }
  notification {
    bigint id PK
    bigint seq "from notification_seq"
    bigint user_id FK
    varchar type "COMMENT_REPLY, MENTION, NEW_CHAPTER or REACTION"
    bigint actor_id FK
    bigint novel_id FK
    bigint chapter_id FK
    int event_count
    boolean is_read
  }
  social_notice {
    bigint id PK
    bigint seq "from notification_seq"
    bigint follow_id FK
    bigint user_id FK
    varchar kind "NEW_FOLLOWER, FOLLOW_REQUEST or FOLLOW_REQUEST_ACCEPTED"
    boolean is_read
  }
  push_device {
    bigint id PK
    bigint user_id FK
    varchar token UK
    boolean notifications_enabled
  }
```
