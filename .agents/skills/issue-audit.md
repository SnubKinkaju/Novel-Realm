---
description: Adversarial audit of a single GitHub issue — verify its claims, don't trust its framing, no destructive actions without asking
argument-hint: [issue number]
---

> [!IMPORTANT]
> If no issue number was passed (`$1` is empty), **STOP and ask me which issue to audit**. Do NOT infer it from the current branch, recent commits, or context.

Using `gh` CLI, read issue #$1 (`gh issue view $1`) plus its comments and any linked PRs/issues.

This is an **AUDIT, not an implementation**. Your job is to find out whether the issue is *actually correct*, not to help it along.

## Stay neutral — do NOT be biased by the issue

- Treat every statement in the issue as a **claim/hypothesis to verify**, not a fact.
- Do **not** anchor on the issue's proposed direction, root cause, or solution. The framing may be wrong.
- Actively look for **counter-evidence**: reasons the issue could be mistaken, incomplete, a duplicate, a symptom of something else, or already fixed.
- Consider at least one **alternative explanation** and one **alternative approach** to whatever the issue proposes.

## Verify against reality

- Reproduce / check each claim **in the actual code, data, logs, or behaviour** — not from the description.
- If a claim isn't reproducible or isn't supported by the code, say so explicitly.
- Run **tests, builds, or read-only commands** when needed to confirm or refute a claim: the checks of the table in `AGENTS.md` (the Gradle builds and tests of `apps/mobile` and `apps/api`, the linters of `tools/ci/linters`), focused test runs, `make logs`.

> [!CAUTION]
> **Read-only by default.** Before ANY destructive or state-changing action — editing files, deleting, migrations, schema/DB changes, `git` commits/pushes/branch ops, installs, or commands with side effects — **STOP and ask me first**, explaining exactly what you want to run and why. Never assume permission.

## Deliver the audit

Produce a written verdict (no code changes):

- **Claim-by-claim**: each claim → verified / refuted / unproven, with evidence (file:line, test output, logs).
- **Root cause**: is the issue's diagnosis correct? If not, what's the real cause?
- **Direction**: is the proposed approach sound, or is there a better/safer one? Trade-offs.
- **Validity & priority**: is this issue real, worth doing, a duplicate, or premature?
- **Risks & unknowns**: what could break, what's missing, what still needs checking.

Formatting: **mermaid** for diagrams, **GitHub callouts** for emphasis, no unicode icons / no ASCII art.

> [!IMPORTANT]
> If anything is ambiguous, ask me before concluding. Flag clearly where you are inferring vs. where you have hard evidence.
