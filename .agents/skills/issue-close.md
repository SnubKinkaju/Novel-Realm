---
description: Write the resolution comment for a finished GitHub issue — gather everything that was actually done (deltas, extras, deferrals), post it on my go; I close the issue myself
argument-hint: [issue number]
---

> [!IMPORTANT]
> If no issue number was passed (`$1` is empty), **STOP and ask me which issue this is for**. Do NOT infer it from the current branch, recent commits, or context.

Run this **after** the work is done and reviewed (`/issue-review` passed). The deliverable is a **resolution comment**: the complete, honest record of what shipped for issue #$1 — including where reality diverged from the issue.

> [!CAUTION]
> **You never close the issue.** Closing is mine, manually, always. Do not run `gh issue close`, do not propose closing as a next step, do not set a close reason. Your job ends at the posted comment. (If a merge already closed the issue, leave it closed — never reopen.)

## Phase 1 — Gather the context (read-only, exhaustive)

Do NOT write the comment from memory or from the issue text. Reconstruct what happened from the artefacts:

- **The issue as specified**: `gh issue view $1 --comments` — body, **acceptance criteria**, proposed approach, and every comment (mid-work updates, decisions, corrections). The original body is the **baseline** you will diff against. **The body is what was planned; the comments are what actually happened** — a resolution built from the body alone is wrong by construction.
- **The linked work**: PRs (`gh pr list --search "$1" --state all`, `gh pr view <n>`, `gh pr diff <n>`), and the commits: `git log --grep "#$1" --oneline` + their diffs.
- **The code itself**: read the changed files, not just the diff summary. Tests added, fixtures, migrations, config.
- **The written record**: ADRs, `docs/**` audits/investigations/plans produced for this issue, and any doc the issue is now the authority for.
- **Related issues**: parent/sub-issues, issues this one spawned, issues it closed by side effect, and anything it now unblocks.
- **Evidence of validation**: which suites cover it and their **actual** results (the checks of the table in `AGENTS.md` (the Gradle builds and tests of `apps/mobile` and `apps/api`, the linters of `tools/ci/linters`), focused runs, the real `make dev` stack, the app on a device). Run them if the result isn't already established in this session.

## Phase 2 — Build the delta (this is the real work)

Compare **what was asked** against **what shipped**, and account for every gap:

- **Acceptance criteria, one by one** → met / met differently / not met / dropped — each with evidence (`file:line`, test name, command output).
- **Divergences**: what was done differently from the issue's proposed approach, **and why** — the trigger, the decision, and where it's recorded (ADR, comment, PR). If a divergence was never recorded anywhere, say so.
- **Beyond scope**: what was delivered on top of the issue — and why it was unavoidable here rather than its own issue.
- **Not done**: deferred (→ **which follow-up issue owns it**) or deliberately dropped (→ why). If a deferral has **no owner issue**, flag it and ask me whether to open one before you post.
- **Residual risk / known limitations**: what remains fragile, untested, or unverified.

> [!CAUTION]
> **Never invent, never round up.** Every claim in the comment must be traceable to code, a test result, or a recorded decision. Anything you could not verify is reported as **unverified** — to me, before it reaches the comment. A resolution comment that overstates is worse than no comment.

## Phase 3 — Draft the resolution comment

Structure (adapt the sections to the issue, keep the order):

1. `## Resolution — what this issue delivered, end to end`
2. A `> [!NOTE]` **validation header**: what is implemented/tested/validated, with the concrete suite results.
3. **What shipped**, in numbered sections by theme — mechanism first, not a commit list. Explain how it works, not just that it exists.
4. **Deltas vs the issue**: a table `As specified | What shipped | Why | Evidence`.
5. **Delivered beyond the issue**, with the reason each item landed here.
6. A `> [!IMPORTANT]` **Deferred, with owners** block: each deferral → its owning issue (or an explicit "untracked, decision pending").
7. A `> [!NOTE]` **Material in-repo**: ADRs, audits, plans, harnesses — the paths a future reader needs.

### Voice — write it as me, not as an assistant

The comment is posted from **my** account and reads as **my** words. It is the project owner recording a result, not a report handed to me.

- **First person, declarative**: "the reader now emits...", "I kept X because...". Never "you asked for", "your issue", "here is what I found", "I hope this helps", "let me know".
- **No meta-narration of the session**: no mention of the assistant, the review, the agent, the tools, "as requested", or how the work was carried out conversationally.
- **Technical and direct**, matching the register of the earlier closing comments in this repo: mechanism first, evidence attached, no filler praise, no hedging.

### Never mention version-control state

The comment describes the **result in the repository**, never the delivery mechanics:

- **Banned**: "uncommitted", "not yet committed", "pending commit", "staged", "working tree", "on my local branch", `git status` / `git diff` output, and any wording that dates the comment to a moment in my local workflow.
- Reference **files, tests, ADRs and behaviour** instead. If something genuinely isn't in place yet, that belongs in the **Deferred** block as a scope statement — not as a git-state caveat.

Formatting rules (strict):

- **GitHub callouts** (`> [!NOTE]`, `> [!IMPORTANT]`, `> [!WARNING]`, `> [!CAUTION]`) for emphasis.
- **mermaid** for any diagram (flow, sequence, state) — only when it explains a mechanism.
- **Tables** for deltas and criterion-by-criterion status.
- **NO unicode icons / emojis. NO ASCII art or ASCII graphs.** Plain GitHub-flavoured Markdown only.
- Link to files as permalinks on the default branch, not bare paths, when the reader will want to click.

## Phase 4 — Confirm, then post

1. Show me the **full draft**, plus anything else you propose to touch: acceptance-criteria checklist edits, project Status.
2. **Wait for my explicit "go".** Do not post or edit before it.
3. Post: `gh issue comment $1 --body-file <tmp.md>`
4. Tick the acceptance-criteria checklist in the body only if it's stale **and** I approved it: `gh issue edit $1 --body-file <updated.md>`
5. Report the comment URL. Then **stop** — the issue stays open; I close it myself.

> [!CAUTION]
> **Read-only until my "go"** — that includes `gh issue comment`, `gh issue edit`, labels, and project fields. **Never `gh issue close`**, under any circumstances. **Never `git` commit or push**: I commit.
