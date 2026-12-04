---
description: Verify and fix a GitHub issue with a minimal, tested patch (no commit)
argument-hint: [issue number]
---
> [!IMPORTANT]
> If no issue number was passed (`$1` is empty), **STOP and ask me which issue to fix**. Do NOT infer it from the current branch, recent commits, or context.

Using `gh` CLI, read issue #$1 (`gh issue view $1`).

Not everything in the issue is necessarily worth doing: **weigh the good vs the bad and choose what's best for the project.**
If you are not sure, **ask me the question before acting.**

## Mandatory step before any fix
1. Verify/reproduce each reported point **in the actual code** before modifying anything.
2. If a point is not reproducible, explain why and skip it.
3. Report any additional **security** issues you discover.

## Constraints
- Do **not** refactor unrelated code.
- Prefer **minimal-diff patches**.
- Keep the existing architecture and patterns.
- For **mobile** and **API** code, follow the rules declared under `.weaver/` (`project/checks.json` and `llm/rules.json`).

## Final checks
Weaver runs them for you. End your turn with the report sections that `.weaver/skills/wv-finish.md` declares, under its headings and with every line it asks for, saying how you checked the work; the checks then run on the task's own diff and refuse the stop while anything fails.

Run the checks of the table in `AGENTS.md` (the Gradle builds and tests of `apps/mobile` and `apps/api`, the linters of `tools/ci/linters`) yourself only to shorten that loop, never as the proof that the task is done.

## After resolution (optional)
Using `gh`, update the issue's acceptance-criteria checklist and add a comment explaining what was done.
No unicode icons or ASCII graphs — use **mermaid** and **GitHub callouts**.

> [!CAUTION]
> **DO NOT COMMIT.** I am the only one who should commit. Leave all changes uncommitted.
