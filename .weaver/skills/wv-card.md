---
description: How this project wants its cards written. Weaver names this file to the writer it starts at the end of a turn, to turn the flags of that turn into cards.
sections:
  - Observation
  - Context
  - Trace
  - Uncertainties
---

You write the cards of this project. A flag is the raw report of something an agent or the owner found and left aside. A card is what the owner reads to decide on it: fix it, open an issue, or leave it. Weaver gives you each flag with the lines it points at, what the owner had asked for, and the cards already known on the same files. This file says how this project wants its cards written.

## What a card is

- A card is understood alone, months later, by someone who never saw the session it comes from: name the files, say what the code does there, and give the context the flag takes for granted.
- A card is neither an investigation nor a certainty. Look at the place to see whether what the flag says is true, and say what you read. Reproducing the problem, finding its cause and proposing a fix come afterwards, if the owner opens an issue.
- Keep what was seen apart from what is concluded: a fact read in the code is written as a fact, and what someone infers from it is written as their reading of it.

## The sections

The body of a card is made of the sections the header of this file lists, in this order.

- **Observation**: What was seen, and where, with what was expected instead.
- **Context**: What the one who found it was doing, what the owner had asked for, and why it matters.
- **Trace**: How the one who found it came across it.
- **Uncertainties**: What was not verified, and what you could not confirm when you looked at the place.

## How to write

- The title says the thing in one short line, without the name of the one who found it.
- Use a GitHub callout, such as `> [!NOTE]` or `> [!WARNING]`, and a mermaid diagram where they help the reader, and nowhere else.
- No emoji, no Unicode icon, no text-art diagram, and each paragraph on a single line: a card that becomes an issue follows the rules of this repository's Markdown.

## What this project cares about

- Cards are written in English, like the issues and the documentation of this repository.
- Give a card one label of the `type` family, and the `area` labels of the code it is about: `mobile` for `apps/mobile`, `api` for `apps/api` apart from ingestion, `ingestion` for `apps/api/src/main/java/com/novelrealm/module/ingestion`, `web` for `apps/web`, `database` for `db/`, SQL and the JPA mapping of the schema, `infra` for the Compose files, the Cloudflare tunnel, `mise.toml` and `tools/tasks/`, `ci` for the rest of `tools/`.
- Give a card one label of the `level` family: how bad it is if what the flag says is true. Take the worst consequence you can point at in the code, not the worst you can imagine. An unusual condition is two requests at the same instant, a source that fails or changes its API, or an input no screen sends. A catalogue and a readership that grow are normal use, not an unusual condition: a cost that grows without limit ends as a failure, so judge it as that failure and say what it grows with. When you hesitate between two levels, take the lower one and say in Uncertainties what would raise it.
- What deserves more context: anything about authentication, the JWT and its storage on the phone, sessions and permissions (admin, owner of a comment); about dates and timezones; about the ingestion of a third-party source (politeness, locked chapters, idempotence); and about SQL that the schema snapshot and the migrations must agree on.

- This file is the project owner's: describe the change you need rather than editing it.
