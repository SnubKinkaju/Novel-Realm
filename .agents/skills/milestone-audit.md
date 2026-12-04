---
description: Adversarial audit of every issue in a milestone — verify claims, don't trust framing, plus milestone-level coherence (no code, doc only)
argument-hint:
  - milestone name or number
---
> [!IMPORTANT]
> If no milestone was passed (`$ARGUMENTS` is empty), **STOP and ask me which milestone to audit**. Do NOT infer it from the current branch or context.

Using `gh` CLI, list **all** issues in the **$ARGUMENTS** milestone (`gh issue list --milestone "$ARGUMENTS" --state all`), then `gh issue view <n>` each one (with comments and linked PRs).

This is an **AUDIT, not implementation** — **DO NOT PRODUCE ANY CODE**.

## Part 1 — Audit EACH issue adversarially
Apply the same rigor as a single-issue audit to **every** issue. Do **not** take any issue at face value:

- Treat each issue's statements as **claims to verify**, not facts. Don't anchor on its proposed root cause or solution.
- Look for **counter-evidence**: could it be wrong, a duplicate, a symptom of something else, or already done?
- **Verify against reality**: check claims in the actual code / data / logs; run **read-only** tests/builds/type-checks where it helps confirm or refute.
- Consider an **alternative explanation/approach** where relevant.

Per issue, output:
- **Claims** → verified / refuted / unproven (with evidence: file:line, test output).
- **Context**: enough detail to be actionable? gaps?
- **Fit**: aligns with project goals + the other issues in this milestone?
- **Architecture**: sound, consistent with existing patterns, production-grade?
- **Verdict**: keep / refine / split / drop / duplicate — with reasoning.

## Part 2 — Milestone-level synthesis
- **Coherence**: do the issues form a consistent whole, or do they conflict / overlap?
- **Dependencies & order**: what must come before what? Draw it.
- **Gaps**: what's missing for the milestone to actually be complete?
- **Duplicates / scope creep** across issues.
- **Go / no-go** on starting the build, with the reasoning and any blockers.

> [!CAUTION]
> **Read-only.** Verify by reading and running non-destructive checks only. Before ANY state-changing action (edit, delete, migration, install, `git` write), **STOP and ask me**. Don't modify anything.

## Format
- A **per-issue table/checklist** + the milestone synthesis.
- **mermaid** for the dependency/order graph, **GitHub callouts** for emphasis. No unicode icons / no ASCII art.
- Save the doc to `docs/audits/milestone-$ARGUMENTS-audit.md` and summarize the verdict in chat.

> [!IMPORTANT]
> Flag clearly where you have hard evidence vs. where you're inferring. If anything about scope or priorities is ambiguous, **ask me before finalizing**.
