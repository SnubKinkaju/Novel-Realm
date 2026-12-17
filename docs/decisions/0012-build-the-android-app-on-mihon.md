---
status: proposed
date: 2026-07-24
decision-makers: the owner
---

# Build the Android app on Mihon

## Context and problem statement

The Android app is first a library and a reader: shelves of novels, a chapter list, a reader with its settings, the selection of many items at once and settings screens. [Mihon](https://github.com/mihonapp/mihon), the open-source manga reader for Android, solves the same problems for comics, under the Apache License 2.0. When the app started on 2026-07-24, its tabs were already modelled on Mihon's library, history and browse screens. The question was how much of Mihon to take, under which obligations and which of its principles the rest of the app should follow.

## Considered options

- Design every screen from the Material 3 defaults.
- Take Mihon as a model only, without its code.
- Adapt Mihon's code where it fits, carry its licence and follow its principles of simplicity.

## Decision outcome

Chosen option: "adapt Mihon's code where it fits", because its screens already answer the needs of a reading library. The Apache License 2.0 allows adapted code, as long as the licence and the notices travel with it.

Each adapted Kotlin file opens with the header `// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.`, which marks it as changed from the original. `apps/mobile/THIRD_PARTY_NOTICES.md` names what was adapted: library layouts, reading and selection controls, category management, settings sheets and related components. The root README repeats it under its licence. Most adapted files sit in the design kit (`core/designsystem`), the library, the novel page, the settings and the updates.

The app also follows three principles taken from Mihon. The action determines the safeguard. A category picker commits on confirmation. Removing novels from the library or deleting downloaded chapters in bulk asks before making the change. Undo remains available where it reverses an immediate action, such as a reader display reset. An icon or a state that speaks for itself carries no text label. A row of a list has no overflow menu of its own: its actions live in the selection bars, such as `SelectionActionBar` and `ChapterSelectionBar`.

### Consequences

- Good, because the library, the reader and the selection follow patterns that readers of Mihon already know.
- Good, because fewer dialogs and labels leave the screen to the books and their text.
- Bad, because the header and the notice have to follow every adapted file, by hand.
- Bad, because the adapted code has diverged from Mihon and receives none of its fixes.
- Bad, because no check or reviewer rule holds the three principles, so a screen that asks for confirmation passes every check.

### Confirmation

Nothing automatic holds this decision yet: review keeps the headers and the notice, and the principles. The owner may make the principles a reviewer rule of `.weaver/llm/rules.json`, which [Design system](../design/design-system.md) would then name.

## More information

The first screens of the app, on 2026-07-24, already named their Mihon counterparts, and the redesign on the design kit of 2026-12-06 added the headers and the notice. [Design system](../design/design-system.md) describes the kit, and [The Android app](../architecture/mobile.md) the layers that hold it.
