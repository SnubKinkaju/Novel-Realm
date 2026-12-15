-- =====================================================================
--  Script d'initialisation de la base Novel Realm (PostgreSQL).
--
--  Exécuté AUTOMATIQUEMENT par le conteneur Postgres, UNE SEULE FOIS :
--  à la première création de la base (quand le volume de données est vide).
--  → Pour repartir de zéro : `make clean` (supprime le volume), puis
--    `make dev` / `make db`.
--
--  Convention : fichiers préfixés (01_, 02_, …), exécutés dans l'ordre
--  alphabétique. Les CREATE TABLE sont ordonnés selon les dépendances (FK).
--
--  Timestamps : created_at/updated_at ne sont posés QUE là où une
--  fonctionnalité ou un audit en a besoin. Les tables de référence (genres)
--  et de jointure pure (novel_genre, category_novel) n'en ont pas.
-- =====================================================================

-- ─────────────────────────── Utilisateurs ───────────────────────────
CREATE TABLE IF NOT EXISTS users (
    id          BIGSERIAL PRIMARY KEY,
    pseudo      VARCHAR(255) NOT NULL,
    email       VARCHAR(255) NOT NULL UNIQUE,
    password    VARCHAR(255),                          -- NULL pour un compte OAuth
    provider    VARCHAR(20)  NOT NULL DEFAULT 'LOCAL'
                CHECK (provider IN ('LOCAL', 'GOOGLE')),
    bio         TEXT,                                  -- bio courte du profil (nullable)
    avatar_url  VARCHAR(500),                          -- /uploads/avatars/… ou URL Google
    banner_url  VARCHAR(500),                          -- bannière de profil (optionnelle)
    preferences TEXT,                                  -- préférences JSON (accent, lecteur…)
    language    VARCHAR(16)
                CONSTRAINT users_language_check CHECK (language ~ '^[a-z]{2,3}(-[A-Za-z0-9]{2,8})*$'),
    -- the member is told of new chapters and the app updates the library (2026-12-14_24_library_news)
    auto_library_update BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP NOT NULL,
    updated_at  TIMESTAMP NOT NULL,
    -- the tokens issued before are refused: set at creation and at each password change (2026-12-08_17_session_validity)
    sessions_valid_from TIMESTAMPTZ NOT NULL DEFAULT 'epoch'
);

-- One account per address whatever its case (#115): the API looks every address up with lower(email).
CREATE UNIQUE INDEX IF NOT EXISTS users_email_lower_key ON users (lower(email));

-- ──────────────────────────── Catalogue ─────────────────────────────
CREATE TABLE IF NOT EXISTS novels (
    id              BIGSERIAL PRIMARY KEY,
    slug            VARCHAR(255) UNIQUE,               -- identifiant source (scraping) ; clé d'idempotence
    title           VARCHAR(255) NOT NULL,
    author          VARCHAR(255) NOT NULL,
    description     TEXT NOT NULL,
    cover_image_url VARCHAR(255),
    status          VARCHAR(20) NOT NULL
                    CHECK (status IN ('ONGOING', 'COMPLETED')),
    is_featured     BOOLEAN NOT NULL DEFAULT FALSE,    -- "à la une" sur l'Accueil
    is_nsfw         BOOLEAN NOT NULL DEFAULT FALSE,    -- contenu adulte (filtrage de découverte)
    -- Identité SOURCE + signaux de fraîcheur (ingestion V2 chikari, cf.
    -- db/migrations/2026-08-25_chikari_ingestion.sql et docs/features/ingestion.md).
    source                 VARCHAR(32),                -- ex. "chikari" ; NULL = roman hérité
    source_id              BIGINT,                     -- id stable chez la source
    source_slug            VARCHAR(255),               -- slug chez la source
    source_chapter_count   INT,                        -- nb de chapitres annoncé (détection de delta)
    source_latest_number   NUMERIC(10,2),              -- dernier n° annoncé
    source_last_chapter_at TIMESTAMPTZ,                -- date du dernier chapitre annoncé
    last_synced_at         TIMESTAMPTZ,                -- dernière synchro réussie
    created_at      TIMESTAMP NOT NULL,
    updated_at      TIMESTAMP NOT NULL
);

-- Un seul roman par (source, source_id) = clé d'idempotence de l'upsert.
-- Index PARTIEL : les romans hérités (source NULL) en sont exemptés.
CREATE UNIQUE INDEX IF NOT EXISTS novels_source_id_uq
    ON novels (source, source_id) WHERE source IS NOT NULL;

-- The editions of a work, one per source that publishes it, keyed by the source and the address of the novel there
-- (2026-12-14_21_works_and_editions): its path on the site, as the app's extension of the source names it, such as
-- /novels/<slug> on chikari. The source 'legacy' holds the novels stored before the catalogue had a source.
CREATE TABLE IF NOT EXISTS novel_editions (
    id               BIGSERIAL PRIMARY KEY,
    novel_id         BIGINT NOT NULL REFERENCES novels(id) ON DELETE CASCADE,
    source           VARCHAR(32) NOT NULL,
    address          VARCHAR(512) NOT NULL,
    language         VARCHAR(16) NOT NULL,
    chapter_count    INT,
    latest_number    NUMERIC(10,2),
    last_chapter_at  TIMESTAMPTZ,
    last_checked_at  TIMESTAMPTZ,
    reported_by      BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_reported_at TIMESTAMPTZ,
    merged_at        TIMESTAMPTZ,                       -- when a merge brought it into its work; null for its own
    -- A change of the fields of its sheet one member reported, until a second one reports it (2026-12-14_23).
    pending_sheet_change VARCHAR(64),
    pending_sheet_by     BIGINT REFERENCES users(id) ON DELETE SET NULL,
    -- The last member who checked it at its site; last_checked_at moves once two members did within the hour.
    reported_check_at    TIMESTAMPTZ,
    reported_check_by    BIGINT REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT novel_editions_source_address_uq UNIQUE (source, address)
);

CREATE INDEX IF NOT EXISTS idx_novel_editions_novel ON novel_editions (novel_id);

-- The merges of two works by an administrator (2026-12-14_25_work_merge): the absorbed work's editions went to the kept
-- work and its row went, and the reads of a novel follow its id to the kept work. kept_novel_id has no foreign key,
-- since the kept work may be absorbed in its turn.
CREATE TABLE IF NOT EXISTS work_merge (
    id                BIGSERIAL PRIMARY KEY,
    kept_novel_id     BIGINT NOT NULL,
    absorbed_novel_id BIGINT NOT NULL,
    absorbed_title    VARCHAR(255) NOT NULL,
    merged_by         BIGINT REFERENCES users(id) ON DELETE SET NULL,
    merged_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT work_merge_absorbed_uq UNIQUE (absorbed_novel_id),
    CONSTRAINT work_merge_two_works_check CHECK (kept_novel_id <> absorbed_novel_id)
);

-- The chapters of an edition. novel_id repeats the work of the edition, which the queries by novel read.
CREATE TABLE IF NOT EXISTS chapters (
    id             BIGSERIAL PRIMARY KEY,
    novel_id       BIGINT NOT NULL REFERENCES novels(id) ON DELETE CASCADE,
    edition_id     BIGINT NOT NULL REFERENCES novel_editions(id) ON DELETE CASCADE,
    chapter_number INT NOT NULL,                       -- ordre dans le roman
    title          VARCHAR(255) NOT NULL,
    content        TEXT NOT NULL,
    source_number  NUMERIC(10,2),                      -- n° réel chez la source (float, ex. 1.5)
    locked         BOOLEAN NOT NULL DEFAULT FALSE,     -- chapitre premium / verrouillé côté source
    address        VARCHAR(512),                       -- its path at its source as the app names it, or null
    published_at   TIMESTAMPTZ,                        -- when the source published it, once reported
    -- The member whose report alone vouches for it, until another member lists it (2026-12-14_23_sheet_reports).
    unconfirmed_by BIGINT REFERENCES users(id) ON DELETE CASCADE,
    -- Added by a report before chapters the edition held: its number comes after chapters it precedes on the site.
    listed_late    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMP NOT NULL,                 -- "derniers chapitres" (Accueil)
    updated_at     TIMESTAMP NOT NULL,
    -- The key of a chapter within its edition: two editions of a merged work may hold the same number.
    CONSTRAINT chapters_edition_chapter_uq UNIQUE (edition_id, chapter_number)
);

-- One chapter per address within an edition, the key of the chapters a sheet report adds
-- (2026-12-14_23_sheet_reports); a chapter without an address, as a legacy chapter is, is left out.
CREATE UNIQUE INDEX IF NOT EXISTS chapters_edition_address_uq
    ON chapters (edition_id, address) WHERE address IS NOT NULL;

-- The reads of the chapters of a work, in the order of their numbers.
CREATE INDEX IF NOT EXISTS idx_chapters_novel_number ON chapters (novel_id, chapter_number);

-- The chapters a member alone vouches for, which the deletion of the member removes.
CREATE INDEX IF NOT EXISTS idx_chapters_unconfirmed ON chapters (unconfirmed_by) WHERE unconfirmed_by IS NOT NULL;

-- Genres : table de référence (Fantasy, Romance, …).
CREATE TABLE IF NOT EXISTS genres (
    id    BIGSERIAL PRIMARY KEY,
    name  VARCHAR(100) NOT NULL UNIQUE
);

-- Jointure M:N  novels ⇄ genres.
CREATE TABLE IF NOT EXISTS novel_genre (
    novel_id  BIGINT NOT NULL REFERENCES novels(id) ON DELETE CASCADE,
    genre_id  BIGINT NOT NULL REFERENCES genres(id) ON DELETE CASCADE,
    PRIMARY KEY (novel_id, genre_id)
);

-- ───────────────────────── Bibliothèque perso ───────────────────────
-- Romans suivis par un utilisateur, avec son statut de lecture.
CREATE TABLE IF NOT EXISTS library_entry (
    user_id   BIGINT NOT NULL REFERENCES users(id)  ON DELETE CASCADE,
    novel_id  BIGINT NOT NULL REFERENCES novels(id) ON DELETE CASCADE,
    edition_id BIGINT NOT NULL REFERENCES novel_editions(id), -- the edition the member reads the novel in
    status    VARCHAR(20) NOT NULL
              CHECK (status IN ('PLAN_TO_READ', 'READING', 'COMPLETED', 'PAUSED')), 
    added_at  TIMESTAMP NOT NULL,                      -- tri "date d'ajout"
    PRIMARY KEY (user_id, novel_id)
);

-- Les lecteurs d'un roman, prévenus de ses nouveaux chapitres.
CREATE INDEX IF NOT EXISTS idx_library_entry_novel
    ON library_entry (novel_id);

-- The readers of an edition, told of the chapters reported of it (2026-12-14_24_library_news).
CREATE INDEX IF NOT EXISTS idx_library_entry_edition
    ON library_entry (edition_id);

-- Étagères créées par l'utilisateur pour ranger sa bibliothèque.
CREATE SEQUENCE IF NOT EXISTS category_position_seq;
CREATE TABLE IF NOT EXISTS categories (
    id       BIGSERIAL PRIMARY KEY,
    user_id  BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name     VARCHAR(100) NOT NULL,
    position BIGINT NOT NULL DEFAULT nextval('category_position_seq'),
    UNIQUE (user_id, name),
    CONSTRAINT categories_user_id_id_uq UNIQUE (user_id, id),
    CONSTRAINT categories_position_nonnegative CHECK (position >= 0),
    CONSTRAINT categories_user_position_uq UNIQUE (user_id, position) DEFERRABLE INITIALLY IMMEDIATE
);
ALTER SEQUENCE category_position_seq OWNED BY categories.position;

CREATE TABLE IF NOT EXISTS category_novel (
    category_id BIGINT NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    novel_id    BIGINT NOT NULL REFERENCES novels(id) ON DELETE CASCADE,
    user_id     BIGINT NOT NULL,
    PRIMARY KEY (category_id, novel_id),
    CONSTRAINT category_novel_owner_fk FOREIGN KEY (user_id, category_id)
        REFERENCES categories (user_id, id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_category_novel_entry ON category_novel (user_id, novel_id);

CREATE FUNCTION fill_shelf_member_owner() RETURNS trigger
        LANGUAGE plpgsql AS $owner$
        BEGIN
            SELECT c.user_id INTO NEW.user_id FROM categories c WHERE c.id = NEW.category_id;
            RETURN NEW;
        END
        $owner$;
CREATE TRIGGER category_novel_fill_owner BEFORE INSERT ON category_novel
    FOR EACH ROW WHEN (NEW.user_id IS NULL) EXECUTE FUNCTION fill_shelf_member_owner();

-- No override means UNCATEGORIZED, also after the configured shelf is deleted.
CREATE TABLE IF NOT EXISTS library_shelf_preference (
    user_id bigint PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    mode varchar(8) NOT NULL,
    category_id bigint,
    CONSTRAINT library_shelf_preference_mode_ck CHECK (
        (mode = 'ASK' AND category_id IS NULL) OR (mode = 'CATEGORY' AND category_id IS NOT NULL)),
    CONSTRAINT library_shelf_preference_owner_fk FOREIGN KEY (user_id, category_id)
        REFERENCES categories (user_id, id) ON DELETE CASCADE
);

-- ───────────────────────── Progression de lecture ───────────────────
-- État de lecture d'un chapitre pour un utilisateur (lu, position, date).
CREATE TABLE IF NOT EXISTS chapter_progress (
    user_id          BIGINT NOT NULL REFERENCES users(id)    ON DELETE CASCADE,
    chapter_id       BIGINT NOT NULL REFERENCES chapters(id) ON DELETE CASCADE,
    is_read          BOOLEAN NOT NULL DEFAULT FALSE,
    scroll_position  INT NOT NULL DEFAULT 0,            -- reprise dans le chapitre
    read_at          TIMESTAMP NOT NULL,                -- historique / reprendre / tri
    last_opened_at    timestamptz,
    last_finished_at  timestamptz,
    PRIMARY KEY (user_id, chapter_id)
);

CREATE INDEX IF NOT EXISTS idx_chapter_progress_opened
    ON chapter_progress (user_id, last_opened_at DESC, chapter_id DESC)
    WHERE last_opened_at IS NOT NULL;

CREATE TABLE IF NOT EXISTS chapter_list_view (
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    novel_id bigint REFERENCES novels(id) ON DELETE CASCADE,
    read_filter varchar(16) CHECK (read_filter IN ('ALL', 'UNREAD', 'IN_PROGRESS', 'READ')),
    bookmarked_only boolean,
    sort_by varchar(12) CHECK (sort_by IN ('NUMBER', 'TITLE', 'ADDED_AT')),
    sort_direction varchar(4) CHECK (sort_direction IN ('ASC', 'DESC')),
    display_mode varchar(20) CHECK (display_mode IN ('TITLE_AND_NUMBER', 'NUMBER_ONLY')),
    CONSTRAINT chapter_list_view_scope_uq UNIQUE NULLS NOT DISTINCT (user_id, novel_id),
    CONSTRAINT chapter_list_view_nonempty_ck CHECK (
        num_nonnulls(read_filter, bookmarked_only, sort_by, sort_direction, display_mode) > 0
    )
);

-- ───────────────────────── Favoris de chapitre ──────────────────────
-- Marque-pages : chapitres mis en favori par un utilisateur.
CREATE TABLE IF NOT EXISTS chapter_favorite (
    user_id       BIGINT NOT NULL REFERENCES users(id)    ON DELETE CASCADE,
    chapter_id    BIGINT NOT NULL REFERENCES chapters(id) ON DELETE CASCADE,
    favorited_at  TIMESTAMP NOT NULL,                    -- tri "ajoutés récemment"
    PRIMARY KEY (user_id, chapter_id)
);

-- ──────────────────────── Avis sur un roman ─────────────────────────
-- Une note (1 à 5 étoiles) + un commentaire facultatif. UN SEUL avis par
-- couple (utilisateur, roman) : on modifie le sien, on n'en empile pas.
CREATE TABLE IF NOT EXISTS review (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT   NOT NULL REFERENCES users(id)  ON DELETE CASCADE,
    novel_id    BIGINT   NOT NULL REFERENCES novels(id) ON DELETE CASCADE,
    rating      SMALLINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    body        TEXT,                                    -- commentaire (facultatif)
    created_at  TIMESTAMP NOT NULL,
    updated_at  TIMESTAMP NOT NULL,
    UNIQUE (user_id, novel_id)
);

-- Liste des avis d'un roman, les plus récents d'abord (page « fiche »).
CREATE INDEX IF NOT EXISTS idx_review_novel_created
    ON review (novel_id, created_at DESC);

-- ─────────────────── Commentaires de fin de chapitre ────────────────
-- Messages laissés sous un chapitre (#41). Contrairement à `review`, un
-- lecteur peut en écrire autant qu'il veut sur le même chapitre.
--
-- parent_id : NULL = le message ouvre un fil ; sinon il pointe TOUJOURS
-- vers un message racine. Le service refuse d'aller plus profond — au-delà
-- d'un niveau, l'indentation devient illisible sur un téléphone.
--
-- deleted_at : suppression DOUCE. Effacer la ligne détacherait les réponses
-- accrochées dessus. Un message supprimé sans réponse sort simplement de la
-- liste ; s'il en porte encore, il y reste en « pierre tombale ».
CREATE TABLE IF NOT EXISTS chapter_comment (
    id          BIGSERIAL PRIMARY KEY,
    chapter_id  BIGINT NOT NULL REFERENCES chapters(id)     ON DELETE CASCADE,
    user_id     BIGINT NOT NULL REFERENCES users(id)        ON DELETE CASCADE,
    parent_id   BIGINT          REFERENCES chapter_comment(id) ON DELETE CASCADE,
    body        TEXT NOT NULL,
    -- Réservée à l'étape « anti-spoil » de #41 : la colonne est posée
    -- maintenant pour s'épargner une migration, l'API ne l'expose pas encore.
    is_spoiler  BOOLEAN NOT NULL DEFAULT FALSE,
    -- GIF joint (issue #45, §5) : deux URL du fournisseur (animée + image figée),
    -- jamais un fichier chez nous. NULL = message texte ordinaire ; quand
    -- gif_url est posée, body PEUT être vide (règle tenue par le service).
    gif_url         VARCHAR(500),
    gif_preview_url VARCHAR(500),
    gif_id          VARCHAR(100),                     -- the provider's id, NULL before 2026-12-16
    gif_width       INT CHECK (gif_width >= 0),
    gif_height      INT CHECK (gif_height >= 0),
    created_at  TIMESTAMP NOT NULL,
    updated_at  TIMESTAMP NOT NULL,
    deleted_at  TIMESTAMP                                   -- NULL = message vivant
);

-- Fils d'un chapitre, les plus récents d'abord (liste du lecteur).
CREATE INDEX IF NOT EXISTS idx_chapter_comment_chapter_created
    ON chapter_comment (chapter_id, created_at DESC);

-- Réponses d'un fil : chargées en UN appel pour toute une page de fils.
CREATE INDEX IF NOT EXISTS idx_chapter_comment_parent
    ON chapter_comment (parent_id);

-- Garde-fou anti-rafale : « cet utilisateur a-t-il écrit ces 15 dernières secondes ? »
CREATE INDEX IF NOT EXISTS idx_chapter_comment_user_created
    ON chapter_comment (user_id, created_at DESC);

-- ──────────────────── Annotations de passage (#41) ──────────────────
-- Tout ce qui s'accroche à un PASSAGE d'un chapitre : citation, réaction,
-- surlignage, commentaire de passage. Une seule table car tous partagent
-- exactement la même chose — l'ancre. Seul `kind = 'QUOTE'` est produit
-- aujourd'hui ; les autres valeurs sont posées d'avance pour ne pas avoir
-- à migrer quand elles arriveront.
--
-- L'ANCRE = block_index + text_hash. L'index seul se décale dès qu'un
-- chapitre est ré-ingéré avec un bloc de plus ; l'empreinte permet de
-- retrouver le bloc ailleurs, ou de constater qu'il a disparu.
--
-- quoted_text est FIGÉ à la capture : la collection de citations doit
-- rester lisible même si le chapitre change ou disparaît. L'ancre n'est
-- qu'un bonus, elle sert le bouton « aller au passage ».
CREATE TABLE IF NOT EXISTS passage_annotation (
    id            BIGSERIAL PRIMARY KEY,
    chapter_id    BIGINT NOT NULL REFERENCES chapters(id) ON DELETE CASCADE,
    user_id       BIGINT NOT NULL REFERENCES users(id)    ON DELETE CASCADE,
    block_index   INT NOT NULL,                            -- position du bloc
    text_hash     VARCHAR(32) NOT NULL,                    -- empreinte du bloc
    start_offset  INT NOT NULL,                            -- début dans le bloc (inclus)
    end_offset    INT NOT NULL,                            -- fin dans le bloc (exclu)
    kind          VARCHAR(20) NOT NULL
                  CHECK (kind IN ('REACTION', 'COMMENT', 'HIGHLIGHT', 'QUOTE')),
    quoted_text   TEXT,                                    -- figé à la capture
    emoji         VARCHAR(16),                             -- réservé aux réactions
    body          TEXT,                                    -- réservé aux commentaires/notes
    is_private    BOOLEAN NOT NULL DEFAULT TRUE,
    is_spoiler    BOOLEAN NOT NULL DEFAULT FALSE,
    -- GIF joint (issue #45, §5 — commentaires uniquement) : mêmes règles
    -- qu'en fin de chapitre.
    gif_url         VARCHAR(500),
    gif_preview_url VARCHAR(500),
    gif_id          VARCHAR(100),                     -- the provider's id, NULL before 2026-12-16
    gif_width       INT CHECK (gif_width >= 0),
    gif_height      INT CHECK (gif_height >= 0),
    -- Réponse à un autre commentaire de passage (#41, §4). Un seul niveau :
    -- au-delà, l'indentation devient illisible sur un téléphone. Supprimer
    -- un message emporte ses réponses — un fil de trois messages accroché à
    -- une ligne n'a pas de conversation à préserver.
    parent_id     BIGINT REFERENCES passage_annotation(id) ON DELETE CASCADE,
    created_at    TIMESTAMP NOT NULL,
    -- Une citation peut couvrir plusieurs paragraphes : elle va de
    -- (block_index, start_offset) à (end_block_index, end_offset), et
    -- quote_range_hash est l'empreinte du texte cité, qui retrouve l'ancre
    -- après une ré-ingestion. Les deux restent NULL pour une citation d'un
    -- seul paragraphe et pour tout ce qui n'est pas une citation.
    end_block_index  INT,
    quote_range_hash VARCHAR(32),
    -- The neighbours of the anchored paragraph, frozen when the row is written: the hash of the paragraph before
    -- (NULL on the first one) and after (NULL on the last one). A comment also keeps the first 150 characters of its
    -- paragraph, shown once the paragraph is gone (db/migrations/2026-12-14_22_passage_three_hashes.sql).
    prev_hash        VARCHAR(32),
    next_hash        VARCHAR(32),
    excerpt          VARCHAR(150),
    -- The app sends the text of a quote, which the API and the database both cap at 500 characters.
    CONSTRAINT passage_annotation_quoted_text_length_check CHECK (length(quoted_text) <= 500),
    CONSTRAINT passage_annotation_quote_range_check CHECK (
        (end_block_index IS NULL AND quote_range_hash IS NULL)
        OR (kind = 'QUOTE' AND end_block_index IS NOT NULL AND end_block_index > block_index
            AND quote_range_hash IS NOT NULL)
    )
);

-- Page « Mes citations » : les miennes, les plus récentes d'abord.
CREATE INDEX IF NOT EXISTS idx_passage_annotation_user_kind_created
    ON passage_annotation (user_id, kind, created_at DESC);

-- Résolution d'ancre (« aller au passage »).
CREATE INDEX IF NOT EXISTS idx_passage_annotation_chapter_block
    ON passage_annotation (chapter_id, block_index);

-- Agrégats par bloc (#41, §4) : l'écran de lecture demande en UN appel
-- l'activité de tous les blocs du chapitre. `kind` en deuxième position
-- rend réactions et commentaires contigus, sans relire les citations.
CREATE INDEX IF NOT EXISTS idx_passage_annotation_chapter_kind_block
    ON passage_annotation (chapter_id, kind, block_index);

-- Block reactions are multi-emoji, as on Discord: a reader may put 👍 and 🔥 on
-- the same paragraph, one REACTION row per emoji, so there is no "one reaction
-- per passage" index any more (db/migrations/2026-08-22_block_reactions_multi.sql).
-- The same emoji twice on one anchor is refused here, as the last guard behind
-- the service, which locks the reader and toggles: two taps at once would
-- otherwise both insert (db/migrations/2026-12-08_15_block_reaction_once.sql). The
-- block index is part of the key, so two paragraphs with the same text each hold
-- their own reaction. The emoji is compared without its presentation selectors:
-- ❤ and ❤️ are one reaction. The tallies use idx_passage_annotation_chapter_kind_block.
CREATE UNIQUE INDEX IF NOT EXISTS uq_passage_annotation_reaction_once
    ON passage_annotation (chapter_id, user_id, block_index, text_hash,
                           (regexp_replace(emoji, U&'[\FE0E\FE0F]', '', 'g')))
    WHERE kind = 'REACTION';

-- Fil d'un passage, du plus ancien au plus récent : une discussion se lit
-- dans l'ordre où elle s'est tenue. Interrogé par EMPREINTE — cherché à
-- l'index, un fil reviendrait vide après une ré-ingestion alors que les
-- messages sont toujours là (#41, §2 : jamais de passage perdu en silence).
CREATE INDEX IF NOT EXISTS idx_passage_annotation_thread
    ON passage_annotation (chapter_id, text_hash, kind, created_at);

-- Les réponses d'un message racine (#41, §4). Sans cet index, afficher un fil
-- parcourt toute la table pour retrouver les réponses de chaque message.
--
-- Il manquait ici alors que db/migrations/2026-08-05_passage_replies.sql le
-- crée : une base neuve avait donc la colonne parent_id — déclarée plus haut
-- dans le CREATE TABLE — mais pas son index. Exemple concret de ce que coûte
-- de décrire le même schéma à deux endroits ; « make check-schema » compare
-- désormais les deux chemins pour que ça ne repasse plus inaperçu.
CREATE INDEX IF NOT EXISTS idx_passage_annotation_parent
    ON passage_annotation (parent_id);

-- The design of a quote card, so that every member prints the card its author made: the JSON La Forge saves, and the
-- photo a card drawn on a photo shows. Deleting the quote deletes its card.
CREATE TABLE IF NOT EXISTS quote_card (
    quote_id   bigint PRIMARY KEY REFERENCES passage_annotation (id) ON DELETE CASCADE,
    design     text NOT NULL CHECK (length(design) <= 8192),
    photo_url  varchar(512),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- ──────────────── Mentions @pseudo (issue #45, §2) ──────────────────
-- Résolues à la PUBLICATION : le texte garde « @pseudo » tel que tapé,
-- cette table fige QUI était visé (l'id) et SOUS QUEL NOM (handle).
-- Un renommage ultérieur ne casse donc ni le lien ni la mise en évidence.
--
-- source_kind + source_id : un commentaire vit dans deux tables selon son
-- emplacement (chapter_comment, passage_annotation) — pas de FK possible.
-- En contrepartie, PassageSocialService purge les mentions quand il
-- supprime un commentaire de passage (ceux de chapitre restent : pierre
-- tombale, jamais effacés).
CREATE TABLE IF NOT EXISTS comment_mention (
    id                 BIGSERIAL PRIMARY KEY,
    source_kind        VARCHAR(20) NOT NULL
                       CHECK (source_kind IN ('CHAPTER_COMMENT', 'PASSAGE_COMMENT')),
    source_id          BIGINT NOT NULL,
    mentioned_user_id  BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    handle             VARCHAR(255) NOT NULL,               -- pseudo tel que tapé
    created_at         TIMESTAMP NOT NULL,
    -- Mentionner deux fois la même personne dans un message = une mention.
    CONSTRAINT comment_mention_once_uq UNIQUE (source_kind, source_id, mentioned_user_id)
);

-- Les mentions d'une page de fils passent par l'index de la contrainte
-- unique ; celui-ci sert la cascade d'un compte supprimé.
CREATE INDEX IF NOT EXISTS idx_comment_mention_user
    ON comment_mention (mentioned_user_id);

-- ──────────────── Réactions emoji sur les commentaires ───────────────
-- Le pendant, sur les COMMENTAIRES, des réactions déjà présentes sur les
-- PASSAGES (passage_annotation.emoji). Plusieurs emojis par lecteur sont
-- permis (façon Discord) ; poser deux fois le même n'en compte qu'un.
--
-- Polymorphe comme comment_mention : source_kind + source_id désignent la
-- ligne (chapter_comment ou passage_annotation), pas de FK possible — les
-- services purgent les réactions des commentaires de passage supprimés.
-- L'emoji est stocké tel quel : le bouton « + » ouvre le clavier complet,
-- la validation est côté service, pas en base.
-- Détail complet et rationale : db/migrations/2026-08-22_comment_reactions.sql
CREATE TABLE IF NOT EXISTS comment_reaction (
    id           BIGSERIAL PRIMARY KEY,
    source_kind  VARCHAR(20) NOT NULL
                 CHECK (source_kind IN ('CHAPTER_COMMENT', 'PASSAGE_COMMENT')),
    source_id    BIGINT NOT NULL,
    user_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    emoji        VARCHAR(16) NOT NULL,
    created_at   TIMESTAMP NOT NULL,
    CONSTRAINT comment_reaction_once_uq
        UNIQUE (source_kind, source_id, user_id, emoji)
);

-- Les réactions d'une page de fils passent par l'index de la contrainte
-- unique ; celui-ci sert les réactions fréquentes d'un lecteur et la
-- cascade d'un compte supprimé.
CREATE INDEX IF NOT EXISTS idx_comment_reaction_user
    ON comment_reaction (user_id, created_at DESC);

-- Votes (pouce vert / pouce rouge) sur les commentaires.
-- Polymorphe comme comment_reaction : source_kind + source_id désignent la
-- ligne, pas de FK possible — les services purgent les votes des commentaires
-- supprimés. value ∈ {-1, +1} : « neutre » = absence de ligne, jamais 0.
-- UNIQUE (source_kind, source_id, user_id) : un seul vote par lecteur et par
-- message (changer d'avis met à jour la ligne, revoter le même sens la retire).
-- Détail complet et rationale : db/migrations/2026-08-23_comment_votes.sql
CREATE TABLE IF NOT EXISTS comment_vote (
    id           BIGSERIAL PRIMARY KEY,
    source_kind  VARCHAR(20) NOT NULL
                 CHECK (source_kind IN ('CHAPTER_COMMENT', 'PASSAGE_COMMENT')),
    source_id    BIGINT NOT NULL,
    user_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    value        SMALLINT NOT NULL CHECK (value IN (-1, 1)),
    created_at   TIMESTAMP NOT NULL,
    CONSTRAINT comment_vote_once_uq
        UNIQUE (source_kind, source_id, user_id)
);

-- Les votes d'une page de fils passent par l'index de la contrainte
-- unique ; celui-ci sert la cascade d'un compte supprimé.
CREATE INDEX IF NOT EXISTS idx_comment_vote_user
    ON comment_vote (user_id);

-- ──────────────────────────── GIF favoris ───────────────────────────
-- The favourite GIFs of a member, kept by the server so that they follow
-- the member to a new phone. The whole GIF is kept, not its id alone: the
-- search may never return a favourite again. Provider URLs only, and at
-- most 200 per member, both held by the service.
-- Detail: db/migrations/2026-12-08_10_gif_favorites.sql
CREATE TABLE IF NOT EXISTS gif_favorite (
    user_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    gif_id       VARCHAR(100) NOT NULL,                 -- the provider's id of the GIF
    url          VARCHAR(500) NOT NULL,                 -- the animated GIF
    preview_url  VARCHAR(500) NOT NULL,                 -- its still image
    width        INT NOT NULL CHECK (width >= 0),
    height       INT NOT NULL CHECK (height >= 0),
    title        VARCHAR(200),
    added_at     TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (user_id, gif_id)
);

-- The picker lists a member's favourites, the most recent first.
CREATE INDEX IF NOT EXISTS idx_gif_favorite_user_added
    ON gif_favorite (user_id, added_at DESC);

-- ──────────────── Notifications (issue #45, §3) ──────────────────────
-- La cloche : réponses à mes commentaires, mentions. Le CHECK réserve
-- NEW_CHAPTER pour l'issue #22, qui se greffera ici sans migration.
--
-- L'extrait est FIGÉ à la création : une notification raconte ce qui
-- s'est passé, elle survit à la suppression du commentaire d'origine.
-- comment_id est sans FK (table polymorphe) ; actor/novel/chapter sont
-- nullables ET en cascade : un compte ou un roman supprimé emporte ses
-- notifications, qui n'auraient plus rien à ouvrir.
-- seq ordonne les notifications et sert de curseur aux clients ; une
-- notification groupée (les réactions à un commentaire) prend un nouveau
-- seq quand elle grandit. Détail : db/migrations/2026-12-04_push_notifications.sql
CREATE SEQUENCE IF NOT EXISTS notification_seq;

CREATE TABLE IF NOT EXISTS notification (
    id            BIGSERIAL PRIMARY KEY,
    seq           BIGINT NOT NULL DEFAULT nextval('notification_seq'),
    user_id       BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type          VARCHAR(30) NOT NULL
                  CHECK (type IN ('COMMENT_REPLY', 'MENTION', 'NEW_CHAPTER', 'REACTION')),
    actor_id      BIGINT REFERENCES users(id)    ON DELETE CASCADE,
    novel_id      BIGINT REFERENCES novels(id)   ON DELETE CASCADE,
    chapter_id    BIGINT REFERENCES chapters(id) ON DELETE CASCADE,
    comment_kind  VARCHAR(20)
                  CHECK (comment_kind IN ('CHAPTER_COMMENT', 'PASSAGE_COMMENT')),
    comment_id    BIGINT,
    block_index   INT,                                     -- passages : index à l'événement
    excerpt       VARCHAR(200),
    is_read       BOOLEAN NOT NULL DEFAULT FALSE,
    event_count   INT NOT NULL DEFAULT 1,                  -- réactions ou chapitres d'un groupe
    created_at    TIMESTAMP NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER SEQUENCE notification_seq OWNED BY notification.seq;

-- Le badge : COUNT des non-lues, à chaque retour de l'app au premier plan.
CREATE INDEX IF NOT EXISTS idx_notification_user_read
    ON notification (user_id, is_read);

-- La liste et le curseur : les miennes, par seq.
CREATE INDEX IF NOT EXISTS idx_notification_user_seq
    ON notification (user_id, seq DESC);

-- Le groupe non lu des réactions à un commentaire, que rejoint une nouvelle réaction.
CREATE INDEX IF NOT EXISTS idx_notification_open_reaction
    ON notification (user_id, comment_kind, comment_id)
    WHERE type = 'REACTION' AND NOT is_read;

-- Les appareils qu'on sonne par FCM. Un jeton est unique : l'enregistrer
-- depuis un autre compte le réattribue. L'appareil dit s'il affiche les
-- notifications et quels canaux sont actifs.
CREATE TABLE IF NOT EXISTS push_device (
    id                     BIGSERIAL PRIMARY KEY,
    user_id                BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token                  VARCHAR(512) NOT NULL UNIQUE,
    notifications_enabled  BOOLEAN NOT NULL DEFAULT TRUE,
    social_enabled         BOOLEAN NOT NULL DEFAULT TRUE,   -- réponses et mentions
    reactions_enabled      BOOLEAN NOT NULL DEFAULT TRUE,
    chapters_enabled       BOOLEAN NOT NULL DEFAULT TRUE,
    app_version            VARCHAR(20),
    created_at             TIMESTAMPTZ NOT NULL,
    last_seen_at           TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_push_device_user
    ON push_device (user_id);

-- Social preferences are opt-in. An absent row means a public identity and a private library.
CREATE TABLE IF NOT EXISTS social_preference (
    user_id bigint PRIMARY KEY REFERENCES users ON DELETE CASCADE,
    private_profile boolean NOT NULL DEFAULT false,
    share_library boolean NOT NULL DEFAULT false
);

CREATE TABLE IF NOT EXISTS social_shared_shelf (
    user_id bigint NOT NULL,
    shelf_id bigint NOT NULL,
    PRIMARY KEY (user_id, shelf_id),
    FOREIGN KEY (user_id, shelf_id) REFERENCES categories (user_id, id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS social_showcase (
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    position smallint NOT NULL CHECK (position BETWEEN 1 AND 3),
    novel_id bigint NOT NULL REFERENCES novels ON DELETE CASCADE,
    PRIMARY KEY (user_id, position),
    UNIQUE (user_id, novel_id)
);

CREATE TABLE IF NOT EXISTS social_follow (
    id bigserial PRIMARY KEY,
    follower_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    followed_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    status varchar(12) NOT NULL CHECK (status IN ('REQUESTED', 'FOLLOWING')),
    CHECK (follower_id <> followed_id),
    UNIQUE (follower_id, followed_id)
);
CREATE INDEX IF NOT EXISTS social_follow_incoming ON social_follow (followed_id, status, id DESC);
CREATE INDEX IF NOT EXISTS social_follow_outgoing ON social_follow (follower_id, status, id DESC);

-- created_at orders the list of the members a reader blocked, where the block is undone.
-- Detail: db/migrations/2026-12-08_18_social_privacy.sql
CREATE TABLE IF NOT EXISTS social_restriction (
    owner_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    member_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    kind varchar(5) NOT NULL CHECK (kind IN ('BLOCK', 'MUTE')),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    CHECK (owner_id <> member_id),
    PRIMARY KEY (owner_id, member_id, kind)
);

-- A post is the author's words, a free note or about a quote or a review, which it reads live; the book is optional
-- for a note, and the chapter veils it for the readers behind; is_spoiler, its author's declaration, veils it for every
-- other member until they reveal it. hidden_at is the admin's takedown.
CREATE TABLE IF NOT EXISTS social_post (
    id bigserial PRIMARY KEY,
    author_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    kind varchar(16) NOT NULL CONSTRAINT social_post_kind_check CHECK (kind IN ('NOTE', 'QUOTE', 'REVIEW')),
    novel_id bigint REFERENCES novels ON DELETE CASCADE,
    chapter_id bigint REFERENCES chapters ON DELETE CASCADE,
    quote_id bigint REFERENCES passage_annotation ON DELETE CASCADE,
    review_id bigint REFERENCES review ON DELETE CASCADE,
    body text,
    rating smallint CHECK (rating BETWEEN 1 AND 5),
    is_spoiler BOOLEAN NOT NULL DEFAULT FALSE,
    published_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    hidden_at timestamptz,
    CONSTRAINT social_post_shape_check CHECK ((kind = 'NOTE' AND quote_id IS NULL AND review_id IS NULL)
        OR (kind = 'QUOTE' AND quote_id IS NOT NULL AND chapter_id IS NOT NULL AND review_id IS NULL)
        OR (kind = 'REVIEW' AND review_id IS NOT NULL AND quote_id IS NULL)),
    CONSTRAINT social_post_book_check CHECK ((kind = 'NOTE' OR novel_id IS NOT NULL)
        AND (chapter_id IS NULL OR novel_id IS NOT NULL))
);
CREATE INDEX IF NOT EXISTS social_post_feed ON social_post (published_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS social_post_author ON social_post (author_id, published_at DESC, id DESC);
CREATE UNIQUE INDEX IF NOT EXISTS social_post_quote_once ON social_post (quote_id) WHERE quote_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS social_post_review_once ON social_post (review_id) WHERE review_id IS NOT NULL;

-- An uploaded image waits without a post until one binds it; a post that goes leaves its images to the orphan job.
CREATE TABLE IF NOT EXISTS social_media (
    id bigserial PRIMARY KEY,
    owner_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    post_id bigint REFERENCES social_post ON DELETE SET NULL,
    position smallint CHECK (position BETWEEN 0 AND 3),
    url varchar(512) NOT NULL,
    width int NOT NULL CHECK (width > 0),
    height int NOT NULL CHECK (height > 0),
    colour int NOT NULL,
    alt varchar(500),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    UNIQUE (post_id, position)
);
CREATE INDEX IF NOT EXISTS social_media_owner ON social_media (owner_id, created_at DESC);
CREATE INDEX IF NOT EXISTS social_media_orphan ON social_media (created_at) WHERE post_id IS NULL;

-- « Masquer »: the posts a member no longer wants to see.
CREATE TABLE IF NOT EXISTS social_hidden_post (
    owner_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    post_id bigint NOT NULL REFERENCES social_post ON DELETE CASCADE,
    PRIMARY KEY (owner_id, post_id)
);

-- The profile's customisation, here because the pinned quote refers to social_post.
ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS show_comments boolean NOT NULL DEFAULT false;
ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS show_stats boolean NOT NULL DEFAULT false;
ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS accent varchar(16)
    CHECK (accent IN ('none', 'crimson', 'ember', 'amber', 'emerald', 'azure', 'violet'));
ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS pinned_post_id bigint REFERENCES social_post ON DELETE SET NULL;
ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS terms_accepted_at timestamptz;
-- How far a member lets the spoiler gate go: by their reading, on every novel, or only on what is marked.
ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS spoiler_mode varchar(8) NOT NULL DEFAULT 'READING'
    CHECK (spoiler_mode IN ('READING', 'ALWAYS', 'NEVER'));

-- Retain the key after withdrawal so an offline retry cannot publish the text again.
CREATE TABLE IF NOT EXISTS social_post_receipt (
    author_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    request_key varchar(128) NOT NULL,
    fingerprint varchar(64) NOT NULL,
    post_id bigint REFERENCES social_post ON DELETE SET NULL,
    PRIMARY KEY (author_id, request_key)
);
CREATE INDEX IF NOT EXISTS social_post_receipt_post ON social_post_receipt (post_id);

CREATE TABLE IF NOT EXISTS social_reaction (
    post_id bigint NOT NULL REFERENCES social_post ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    PRIMARY KEY (post_id, user_id)
);

CREATE TABLE IF NOT EXISTS social_reply (
    id bigserial PRIMARY KEY,
    post_id bigint NOT NULL REFERENCES social_post ON DELETE CASCADE,
    author_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    body varchar(2000) NOT NULL,
    published_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS social_reply_thread ON social_reply (post_id, id);

-- A report is about a member, a post, or a reply under a post, which keeps its post too; removed content leaves its
-- report with a NULL id. Detail of REPLY: db/migrations/2026-12-08_18_social_privacy.sql
CREATE TABLE IF NOT EXISTS social_report (
    id bigserial PRIMARY KEY,
    reporter_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    member_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    kind varchar(6) NOT NULL CONSTRAINT social_report_kind_check CHECK (kind IN ('MEMBER', 'POST', 'REPLY')),
    post_id bigint REFERENCES social_post ON DELETE SET NULL,
    reply_id bigint REFERENCES social_reply ON DELETE SET NULL,
    reason varchar(1000),
    reason_code varchar(16) CHECK (reason_code IN ('SPOILER', 'HARASSMENT', 'INAPPROPRIATE', 'SPAM', 'OTHER')),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    reviewed_at timestamptz,
    CONSTRAINT social_report_shape_check CHECK (reporter_id <> member_id
        AND (kind IN ('POST', 'REPLY') OR post_id IS NULL)
        AND (kind = 'REPLY' OR reply_id IS NULL)),
    CONSTRAINT social_report_reason_check CHECK (reason_code IS NOT NULL OR reason IS NOT NULL)
);
CREATE UNIQUE INDEX IF NOT EXISTS social_report_member ON social_report (reporter_id, member_id) WHERE kind = 'MEMBER';
CREATE UNIQUE INDEX IF NOT EXISTS social_report_post ON social_report (reporter_id, post_id) WHERE kind = 'POST';
CREATE UNIQUE INDEX IF NOT EXISTS social_report_reply ON social_report (reporter_id, reply_id) WHERE kind = 'REPLY';

CREATE TABLE IF NOT EXISTS social_notice (
    id bigserial PRIMARY KEY,
    seq bigint NOT NULL DEFAULT nextval('notification_seq'),
    follow_id bigint NOT NULL REFERENCES social_follow ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    actor_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    kind varchar(24) NOT NULL CHECK (kind IN ('NEW_FOLLOWER', 'FOLLOW_REQUEST', 'FOLLOW_REQUEST_ACCEPTED')),
    is_read boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    UNIQUE (follow_id, kind)
);
CREATE INDEX IF NOT EXISTS social_notice_bell ON social_notice (user_id, seq DESC);

-- The readers a member asked not to be suggested again; removing the row undoes it.
CREATE TABLE IF NOT EXISTS social_suggestion_dismissal (
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    member_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    dismissed_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    CHECK (user_id <> member_id),
    PRIMARY KEY (user_id, member_id)
);

-- The old directory and the social projections consult the same live policy before paging.
CREATE OR REPLACE FUNCTION social_blocked(viewer bigint, member bigint) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT EXISTS (SELECT 1 FROM social_restriction WHERE kind = 'BLOCK'
        AND ((owner_id = viewer AND member_id = member) OR (owner_id = member AND member_id = viewer)))
$$;

CREATE OR REPLACE FUNCTION social_hidden(viewer bigint, member bigint) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT social_blocked(viewer, member)
        OR EXISTS (SELECT 1 FROM social_restriction WHERE owner_id = viewer AND member_id = member AND kind = 'MUTE')
        OR EXISTS (SELECT 1 FROM social_report WHERE reporter_id = viewer AND member_id = member AND kind = 'MEMBER')
$$;

CREATE OR REPLACE FUNCTION social_can_read(viewer bigint, member bigint) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT viewer = member OR (NOT social_hidden(viewer, member) AND (
        NOT EXISTS (SELECT 1 FROM social_preference WHERE user_id = member AND private_profile)
        OR EXISTS (SELECT 1 FROM social_follow WHERE follower_id = viewer AND followed_id = member AND status = 'FOLLOWING')
    ))
$$;

-- The one gate of what a member wrote about a chapter: posts, quotes, profile comments, shares and excerpts. It opens to
-- the author and to whoever read that chapter or a later one of its edition: the numbers of two editions of a work
-- never compare. A later chapter is one the edition holds after it in the order of the site, which the server's numbers
-- follow, and whose number at the site, when both have one, is not lower: a chapter a report added late, before
-- chapters already there, opens nothing but itself. Otherwise an item its author marked as a spoiler stays closed, and
-- an unmarked one follows the viewer's mode: open on a novel they have not started in any edition (READING), never
-- open (ALWAYS), always open (NEVER). An item about no chapter is always open.
CREATE OR REPLACE FUNCTION spoiler_open(viewer bigint, author bigint, chapter bigint, marked boolean) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT chapter IS NULL OR viewer = author
        OR EXISTS (SELECT 1 FROM chapters place JOIN chapters later ON later.edition_id = place.edition_id
            AND later.chapter_number >= place.chapter_number
            AND (later.id = place.id OR (NOT later.listed_late AND (later.source_number IS NULL
                OR place.source_number IS NULL OR later.source_number >= place.source_number)))
            JOIN chapter_progress progress ON progress.chapter_id = later.id AND progress.user_id = viewer
            WHERE place.id = chapter AND progress.is_read)
        OR (NOT marked AND CASE coalesce((SELECT spoiler_mode FROM social_preference WHERE user_id = viewer), 'READING')
            WHEN 'NEVER' THEN true
            WHEN 'READING' THEN NOT EXISTS (SELECT 1 FROM chapters place JOIN chapters started ON started.novel_id = place.novel_id
                JOIN chapter_progress progress ON progress.chapter_id = started.id AND progress.user_id = viewer
                WHERE place.id = chapter AND progress.is_read)
            ELSE false END)
$$;

CREATE TABLE IF NOT EXISTS dm_settings (
    user_id bigint PRIMARY KEY REFERENCES users ON DELETE CASCADE,
    audience varchar(12) CHECK (audience IN ('EVERYONE', 'FOLLOWING', 'NOBODY')),
    read_receipts boolean NOT NULL DEFAULT true,
    push_previews boolean NOT NULL DEFAULT true
);

CREATE TABLE IF NOT EXISTS dm_conversation (
    id bigserial PRIMARY KEY,
    kind varchar(8) NOT NULL DEFAULT 'DIRECT' CHECK (kind IN ('DIRECT', 'GROUP')),
    direct_low bigint REFERENCES users ON DELETE CASCADE,
    direct_high bigint REFERENCES users ON DELETE CASCADE,
    first_sender bigint REFERENCES users ON DELETE CASCADE,
    started_at timestamptz,
    stranger boolean NOT NULL DEFAULT false,
    CHECK ((kind = 'DIRECT' AND direct_low IS NOT NULL AND direct_high IS NOT NULL AND direct_low < direct_high)
        OR (kind = 'GROUP' AND direct_low IS NULL AND direct_high IS NULL)),
    CHECK ((first_sender IS NULL) = (started_at IS NULL)),
    UNIQUE (direct_low, direct_high)
);
CREATE INDEX IF NOT EXISTS dm_stranger_starts ON dm_conversation (first_sender, started_at) WHERE stranger;

CREATE TABLE IF NOT EXISTS dm_member (
    conversation_id bigint NOT NULL REFERENCES dm_conversation ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    role varchar(8) NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('OWNER', 'MEMBER')),
    state varchar(8) NOT NULL DEFAULT 'ACTIVE' CHECK (state IN ('ACTIVE', 'REQUEST', 'DECLINED')),
    muted boolean NOT NULL DEFAULT false,
    pinned boolean NOT NULL DEFAULT false,
    archived boolean NOT NULL DEFAULT false,
    read_id bigint NOT NULL DEFAULT 0,
    delivered_id bigint NOT NULL DEFAULT 0,
    seen_id bigint NOT NULL DEFAULT 0,
    PRIMARY KEY (conversation_id, user_id)
);
CREATE INDEX IF NOT EXISTS dm_member_inbox ON dm_member (user_id, state, archived, pinned, conversation_id);

CREATE TABLE IF NOT EXISTS dm_message (
    id bigserial PRIMARY KEY,
    conversation_id bigint NOT NULL,
    sender_id bigint NOT NULL,
    client_id uuid NOT NULL,
    fingerprint char(64) NOT NULL,
    kind varchar(8) NOT NULL CONSTRAINT dm_message_kind_check
        CHECK (kind IN ('TEXT', 'GIF', 'NOVEL', 'CHAPTER', 'QUOTE', 'POST')),
    body varchar(2000),
    gif_url varchar(2048),
    gif_preview_url varchar(2048),
    gif_id varchar(100),
    gif_width integer CHECK (gif_width >= 0),
    gif_height integer CHECK (gif_height >= 0),
    novel_id bigint,
    chapter_id bigint,
    quote_id bigint,
    block_index integer,
    novel_title text,
    chapter_number integer,
    cover_url text,
    quote_text text,
    -- A shared post keeps only its id: each reader of the message reads it live, with their own rights to it.
    post_id bigint,
    reply_to_id bigint,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    edited_at timestamptz,
    removed_at timestamptz,
    UNIQUE (sender_id, client_id),
    UNIQUE (conversation_id, id),
    FOREIGN KEY (conversation_id, sender_id) REFERENCES dm_member ON DELETE CASCADE,
    FOREIGN KEY (conversation_id, reply_to_id) REFERENCES dm_message (conversation_id, id) ON DELETE CASCADE,
    CONSTRAINT dm_message_content_check CHECK (removed_at IS NOT NULL OR CASE kind
        WHEN 'TEXT' THEN body IS NOT NULL AND length(body) BETWEEN 1 AND 2000
        WHEN 'GIF' THEN gif_url IS NOT NULL
        WHEN 'NOVEL' THEN novel_id IS NOT NULL
        WHEN 'CHAPTER' THEN novel_id IS NOT NULL AND chapter_id IS NOT NULL
        WHEN 'QUOTE' THEN novel_id IS NOT NULL AND chapter_id IS NOT NULL AND quote_id IS NOT NULL AND quote_text IS NOT NULL
        WHEN 'POST' THEN post_id IS NOT NULL END)
);

CREATE TABLE IF NOT EXISTS dm_hidden (
    message_id bigint NOT NULL REFERENCES dm_message ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    PRIMARY KEY (message_id, user_id)
);

CREATE TABLE IF NOT EXISTS dm_reaction (
    message_id bigint NOT NULL REFERENCES dm_message ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    emoji text NOT NULL,
    PRIMARY KEY (message_id, user_id)
);

CREATE TABLE IF NOT EXISTS dm_mention (
    message_id bigint NOT NULL REFERENCES dm_message ON DELETE CASCADE,
    user_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    PRIMARY KEY (message_id, user_id)
);

CREATE TABLE IF NOT EXISTS dm_report (
    id bigserial PRIMARY KEY,
    reporter_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    conversation_id bigint NOT NULL REFERENCES dm_conversation ON DELETE CASCADE,
    message_id bigint,
    reason varchar(1000) NOT NULL CHECK (length(trim(reason)) > 0),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    reviewed_at timestamptz,
    FOREIGN KEY (conversation_id, message_id) REFERENCES dm_message (conversation_id, id) ON DELETE CASCADE,
    UNIQUE NULLS NOT DISTINCT (reporter_id, conversation_id, message_id)
);
