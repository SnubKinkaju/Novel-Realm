---
description: Brainstorm a tricky issue with an Excalidraw diagram before writing any code
argument-hint: [issue number]
---

> [!IMPORTANT]
> If no issue number was passed (`$1` is empty), **STOP and ask me which issue to brainstorm**. Do NOT infer it from the current branch, recent commits, or context.

First, read `/mnt/c/Users/idris/Documents/Obsidian/zestones/🧭 Brief Claude Code.md` for context.

I need to **brainstorm before doing anything** — issue #$1 is giving me a headache, so **DO NOT write any code yet**.

Using `gh` CLI, read issue #$1 (`gh issue view $1`) plus the surrounding context (related issues, recent commits, the relevant code).

Then produce **proper visual diagram(s)** saved in my Obsidian vault, under the relevant project's folder, representing:

- **What's happening** — the current situation and the problem this issue raises.
- **What we did** in the current milestone — what's already built.
- **What we're hardening first** — the priorities/order to stabilize.

### Choose the right medium AND the right diagram type

- **Relational / sequential content** (dependencies, ordering, problem→solution mapping, architecture, state) → use **D2** (```d2 block in a `.md`). D2 auto-lays-out real arrows and looks clean. **Prefer D2** for anything with relationships.
- **Mermaid** → acceptable alternative (flowchart, sequence, state, gantt/timeline).
- **Excalidraw** (`.excalidraw.md`) → only for free-form / whiteboard / annotated sketches — and even then it must be **visual**, not text blocks.

### What a GOOD visual is (mandatory)

- **One concept per node, short label.** NEVER paste paragraphs or bullet lists inside a shape.
- **Show relationships with arrows/edges** — the *structure* carries the meaning, not the text.
- **Layout is semantic**: left→right = flow/time/sequence · top→bottom = hierarchy/dependency · side-by-side = comparison.
- **Pick the type that fits the content**: dependency **DAG**, **sequence/timeline**, **before→after** with arrows mapping each problem to its solution, **state machine**, **swimlanes**, **architecture** (components + connections), comparison matrix.
- **Color = semantic & consistent** (e.g. problem = red, solution = green, reuse = blue, decision = amber).

> [!CAUTION]
> **Anti-pattern to avoid:** a grid of colored rectangles each stuffed with bullet-point text and few/no arrows. That is NOT a diagram — it's a list in disguise. If you catch yourself doing that, switch to D2 and redraw it as a flow/DAG with real edges.

For this brainstorm specifically, that usually means: (1) a **problem → solution** map with arrows, (2) a **dependency DAG / sequence** of the issues and phases, (3) a small **reuse** map. Multiple small focused diagrams beat one cluttered one.

After the diagram(s), give a short written brainstorm: the options, their trade-offs, and the open questions.

> [!IMPORTANT]
> Ask me anything ambiguous **before** we commit to a direction. No code until we've agreed on the approach.
