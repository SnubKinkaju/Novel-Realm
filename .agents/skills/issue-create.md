---
description: Investigate & qualify a problem rigorously, then create a well-formed GitHub issue (project, milestone, priority/size, labels) via gh
argument-hint: [short description of the issue]
---

> [!IMPORTANT]
> If no description was passed (`$ARGUMENTS` is empty), **STOP and ask me what the issue is about** before doing anything.

Goal: turn "$ARGUMENTS" into a **clear, verified, well-scoped GitHub issue** — and create it via `gh`. Don't rush to `gh issue create`; qualify first.

## Phase 1 — Identify & qualify (rigorous, read-only)

- **State the problem clearly** in one sentence. Don't assume the framing is right.
- **Reproduce it end-to-end**: run the exact scenario in the actual code/system. If you can't reproduce, say so and **ask me** before creating anything.
- **Adversarial check**: is it real, a duplicate, a symptom of something deeper, or already fixed? Search existing issues (`gh issue list --search ...`) to avoid duplicates.
- **Evidence**: gather concrete proof (file:line, logs, test output, commands run).
- **Scope**: define what's in/out and **acceptance criteria** (checkable).

> [!CAUTION]
> Read-only during Phase 1. The only write action is the final `gh issue create` (+ metadata), and **only after I confirm** (see Phase 4).

## Phase 2 — Draft the issue body

Structure: **Problem** → **Reproduction** (steps + expected vs actual) → **Evidence** → **Root cause / hypothesis** → **Proposed approach** → **Acceptance criteria** (checkbox list) → **Risks / out of scope**.

Formatting rules (strict):

- Use **GitHub callouts** (`> [!NOTE]`, `> [!WARNING]`, `> [!IMPORTANT]`, `> [!CAUTION]`).
- Use **mermaid** for any diagram (flow, sequence, state).
- **NO unicode icons / emojis. NO ASCII art or ASCII graphs.** Plain GitHub-flavoured Markdown only.

## Phase 3 — Determine metadata (via gh)

Inspect what exists and pick the right values; ask me if ambiguous:

- **Repo**: current repo (`gh repo view`).
- **Project**: `gh project list --owner <owner>` → the right board.
- **Milestone**: `gh api repos/{owner}/{repo}/milestones` → pick the matching one.
- **Labels**: `gh label list` → type (bug/feature/chore…), area, and **priority** + **size** labels if they exist.
- **Project fields** (Priority, Size, Status) if it's a Projects v2 board: `gh project field-list <n> --owner <owner>` to get field + option IDs.

## Phase 4 — Confirm, then create

1. Show me the **full draft** (title + body) **and** the chosen **metadata** (project, milestone, labels, priority, size).
2. **Wait for my explicit "go".**
3. Create:
   ```
   gh issue create --title "<title>" --body-file <tmp.md> \
     --label "<...>" --milestone "<...>" [--assignee @me]
   ```
4. Add to the project and set fields:
   ```
   gh project item-add <project> --owner <owner> --url <issue-url>
   gh project item-edit --id <item-id> --field-id <Priority> --single-select-option-id <...>
   gh project item-edit --id <item-id> --field-id <Size> --single-select-option-id <...>
   ```
5. Report the created issue URL + the metadata actually applied.

> [!IMPORTANT]
> If anything is uncertain (which project/milestone/priority/size), **ask me before creating** rather than guessing.
