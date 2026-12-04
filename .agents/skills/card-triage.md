---
description: Go through the cards Weaver keeps with me — check each open card against the code and tell me, with evidence, which ones I can close as fixed, leave, or turn into an issue
argument-hint: [optional filters: --file <path>, --label <family:value>]
---

Weaver keeps what agents and reviewers left for me as cards: what an agent flagged along the way, the findings an author did not fix, the suspicions of a review. I do not read all of them. Your job is to turn them into decisions I can take quickly, so that nothing is lost and nothing piles up.

## Phase 1 — Read the cards

1. `weaver cards $ARGUMENTS`: the cards that wait for me, newest first. `--file <path>` keeps the cards about one file, `--label <family:value>` those that carry a label, `--all` adds the closed ones.
2. `weaver cards <number>`: one card, as Markdown, with where it comes from and the places it points at.
3. Take at most 15 cards in one pass, the oldest first. Say which ones you leave for the next pass.

## Phase 2 — Check each card against the code (read-only)

For each card, find out whether it is still true in the code as it is now. Do not trust its framing: read the code, run the test, reproduce on the real development stack (`mise stack:up`) when the card is about behaviour. Note the evidence: `file:line`, test name, command and output.

| What you find | What you tell me to run |
|---|---|
| It is fixed, and a test or a commit proves it | `weaver close <number> fixed "<the test or the commit>"` |
| It no longer applies, or is not worth doing | `weaver close <number> wontfix "<why, in one sentence I can decide on>"` |
| It is real and worth tracking | `weaver close <number> issue "<why>"`, which files the issue with the labels of the card |
| Two cards are about the same thing | `weaver cards tie <number> <other>` |
| It is real and small enough to fix now | Tell me; fix it only if I ask, as a task of its own |
| You cannot tell | Leave it open and say why in the report |

> [!IMPORTANT]
> Closing a card, correcting it or tying two cards together is mine: those commands refuse to run under an agent. Give me the exact command for each card; do not look for another way to run it.

> [!CAUTION]
> No code change or commit during triage. What you write is the report.

## Phase 3 — Report

End with a table: the number of the card, its subject in one line, your verdict, the evidence, and the command for me to run. Then:

- the subjects that keep coming back, each with what would stop it: a check, a rule or a test. Adding one changes `.weaver/`, which is mine to do;
- what you left for the next pass.
