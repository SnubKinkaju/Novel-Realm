---
status: proposed
date: 2026-12-06
decision-makers: the owner
---

# Gate spoilers by reading progress

## Context and problem statement

What members write about a chapter can reveal what happens in it. The planning canvas of the first version set a strong rule for the passage features: never show the comments of an unread chapter. Inside the reader that rule holds by construction, since the comments of a chapter sit at its end. The social features took this writing out of the reader: posts about a chapter in the feed, comments and quotes on a member's profile, chapters and quotes shared in a direct message, and notifications. Each of these places needed the same answer to one question: may this viewer see this item about this chapter?

## Considered options

- A spoiler mark set by the author, and nothing else.
- A veil that falls on an item once enough members report it as a spoiler.
- One gate in the database that opens an item by the viewer's reading progress, tuned by a mode the viewer chooses.

## Decision outcome

Chosen option: "one gate in the database", because the reading progress the API already stores says how far each viewer has read, which no mark or report can know.

The SQL function `spoiler_open(viewer, author, chapter, marked)` decides for every place. It opens an item about no chapter, an item to its author and an item to a viewer who has read that chapter or a later one of its novel. Otherwise an item its author marked as a spoiler stays veiled, and an unmarked one follows the viewer's `spoiler_mode` in `social_preference`. `READING`, the default, opens it on a novel the viewer has not started; `ALWAYS` never opens it; `NEVER` always does. A viewer can still reveal a single item on demand, and the app offers the mode in its reader settings as **Masquer les spoilers** (hide spoilers).

### Consequences

- Good, because the feed, the profiles, the messages and the notifications veil the same items for the same reasons.
- Good, because a member who has read past a chapter sees its discussion without veils, and one who has not started a novel can still discover it.
- Good, because the rule of the canvas, nothing from an unread chapter, holds by default wherever the writing appears.
- Bad, because the gate trusts `chapter_progress`: reading that has not reached the server yet leaves its items veiled.
- Bad, because the rule lives in the schema, so changing it takes a migration, which is the owner's decision.
- Bad, because each gated row runs subqueries on the viewer's progress, a cost every gated query carries.

### Confirmation

Integration tests run the gate on the PostgreSQL container of the tests, such as `SocialFeedControllerIntegrationTest`, `MemberCommentsControllerIntegrationTest` and `MessageShareServiceIntegrationTest`.

## More information

The gate came with `db/migrations/2026-12-08_13_spoiler_gate.sql` and the author's mark on posts with `2026-12-08_12_post_spoiler.sql`, both committed on 2026-12-06. The automatic veil after reports, planned in the canvas, was never built. [Reading](../features/reading.md) describes the gate from the reader's side.
