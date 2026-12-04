---
description: Review the work done to resolve an issue before committing — verify it actually fixes it, no regressions, no scope creep
argument-hint: [issue number]
---
> [!IMPORTANT]
> If no issue number was passed (`$1` is empty), **STOP and ask me which issue this review is for**. Do NOT infer it from the current branch, recent commits, or context.

Run this **after** an issue fix, **before** committing. It's a verification pass, not more implementation.

Using `gh` CLI, read issue #$1 (`gh issue view $1`) and its **acceptance criteria**. Then look at the work that was done:

- `git status` and `git diff` (uncommitted changes), and/or the branch's commits vs its base.
- Read the actual changed files, not just the diff summary.

## Review adversarially
- **Acceptance criteria**: go through EACH one → met / not met / partial, with evidence (file:line). Don't assume "done" because the issue says so.
- **Correctness**: does the change actually fix the root cause, or just the symptom?
- **Regressions**: what could this break? Check call sites, edge cases, error paths.
- **Scope creep**: flag any change unrelated to the issue.
- **Quality**: follows existing patterns/conventions (rules → `.weaver/project/checks.json` and `.weaver/llm/rules.json`); no debug leftovers, no secrets.

## Verify it runs
- The end-of-task checks already ran on the task's diff. `weaver cards` lists what the agent and the reviewer left for a human.
- Run the specific tests covering the fix, and exercise the change on the real development stack (`mise stack:up`), and in the app with `mise app:run` when the change is about it.
- The checks of the table in `AGENTS.md` (the Gradle builds and tests of `apps/mobile` and `apps/api`, the linters of `tools/ci/linters`) remain available when the report is missing or stale.

## Adversarial testing (actively try to break it)
Don't stop at "tests pass" — **attack the fix**:

1. **Reproduce the original failure**: run the exact scenario the issue described and confirm it's now fixed (not just "looks fixed").
2. **Attack edge cases** relevant to the change: boundaries (0/1/max), empty/null/missing, malformed or hostile input, very large input, unicode, timezone/locale, concurrency / race conditions, partial failure & retries.
3. **Inverse check**: make sure the fix didn't over-correct — the previously-working path must still work.
4. **Write throwaway probing tests** to exercise the above and run them. Report every case that fails or behaves unexpectedly.
5. If a probing case breaks the fix → the verdict is **needs work**, with the failing case spelled out.

> [!CAUTION]
> **Read-only review.** Probing/throwaway tests are fine to run, but **do NOT leave them in the codebase** unless I ask, and **do NOT modify source code to "fix it up"** — report what's wrong and let me decide. Before ANY persistent or state-changing action (adding a test file, editing source, delete, migration, install, `git` commit/push), **STOP and ask me**. **Do NOT commit** — I commit.

## Deliver
- A **criterion-by-criterion checklist**.
- Regressions & risks found.
- Scope-creep / unrelated changes.
- Test/lint/typecheck results **+ adversarial testing results** (which attack cases passed/failed).
- Clear verdict: **ready to commit** or **needs work** (with a precise list of what's missing).

Formatting: **mermaid** for diagrams, **GitHub callouts** for emphasis, no unicode icons / no ASCII art.
