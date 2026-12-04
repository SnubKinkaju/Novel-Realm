---
description: How to end a task that changed files, with the final message Weaver waits for before it checks the work.
headings:
  - Ta demande
  - À valider
  - Trouvé en passant
---

When a task changed files, end it with a message made of these three sections, in this order. Their headings are the signal that the work is finished: Weaver runs the checks of the project only then. A message without them, such as a question or a progress update, leaves the work open and runs no check.

```markdown
## Ta demande

What you did for my request.

Vérification : how you verified it: on the real stack (what passed, what failed, what you skipped and its limits), by tests only, or not at all and why.

## À valider

What I must decide or check before I commit: an exception to a rule, a suppression, a deleted test, a limit you could not remove.

## Trouvé en passant

What you noticed outside my request. Flag each thing with `weaver flag` when you find it, and name it here with the number of its flag. Do not do it in the task, unless the task cannot go on without it: flag it then as fixed in the task.
```

- The `Vérification :` line is required. Every agent here verifies empirically: validate against the real development stack, `mise stack:up` (the API at http://localhost:8080, PostgreSQL behind it), and the mobile app on an emulator or a device when the change is about it; say what you ran and what you saw. No program reads this line, so nothing refuses a message without it: I read it.
- Write one point per subject, and nothing under a heading when there is nothing to say.
- When the checks fail, Weaver sends you back with each failure and its output. Fix them, then end again with the same sections. After three refusals in a row you may stop, and the report tells me what still fails.
- When a reviewer found points on your change, Weaver sends you back with them, numbered F1, F2 and so on. Fix each one or decide to leave it, then answer each in your final message, one line each: `F1 fixed: <what you changed>` or `F1 not fixed: <why>`.
- When you speak of a rule, say what it asks: its name alone tells me nothing.
- This file is the project owner's: describe the change you need rather than editing it.
