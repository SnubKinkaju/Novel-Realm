---
status: proposed
date: 2026-12-06
decision-makers: the owner
---

# Organise the documentation by subject

## Context and problem statement

Until December 2026 `docs/` held six guides side by side, with uppercase names (`ARCHITECTURE.md`, `CI.md`, `CONFIGURATION.md`, `DEPLOYMENT.md`, `DESIGN.md`, `INGESTION.md`). Beside them lay an Excalidraw canvas that GitHub showed as raw JSON. The architecture guide alone spoke to five audiences, and facts repeated across files had drifted, such as the upload limits and the list of modules. The owner asked for a clean structure that keeps the conventions of the repository: lowercase names, no folder that mixes files and folders, Excalidraw drawings in one folder with a versioning convention, and prose rather than bullet points. The question was how to lay out, name and write the guides so that each fact has one place.

## Considered options

- Keep one flat folder of guides.
- Publish a documentation site, such as MkDocs Material, Docusaurus or Starlight.
- Name the folders after the four types of [Diátaxis](https://diataxis.fr/): tutorials, how-to guides, reference and explanation.
- Folders by subject in the repository, rendered by GitHub, with the Diátaxis type of each page announced in the index.

## Decision outcome

Chosen option: "folders by subject, rendered by GitHub", because GitHub already renders Markdown and mermaid, and a contributor looks for a fact by its subject, not by its type.

[Novel Realm documentation](../README.md) indexes every page with its audience and its type. The folders are `architecture`, `features`, `design`, `operations`, `runbooks`, `decisions`, `contributing`, `assets` and `audits`. A folder holds files only or folders only, as a package or a folder of the code does; the one exception is a `README.md` index in a folder of folders, which only `docs/README.md` uses, as `package-info.java` and `index.ts` are the exceptions in the code. Every name is lowercase kebab-case in ASCII, apart from `README.md`, and names its subject, or its task for a how-to guide, with no type, date or version.

Guides are written in paragraphs that explain why; lists hold only parallel items such as steps or options, and tables hold reference data. Diagrams of the system are mermaid, drawn with shapes and strokes rather than fills so that both themes of GitHub read them. Excalidraw serves only illustrations of the product, saved as `.excalidraw.svg` with the scene embedded, in `docs/assets/diagrams/`. A drawing keeps one name for its whole life: git keeps its versions, and a footer inside the canvas reads "Revised YYYY-MM-DD". Decision records follow [MADR 4.0.0](https://adr.github.io/madr/) in its minimal form, as `NNNN-imperative-title.md`.

### Consequences

- Good, because each subject has one folder and each fact one page, which a reader finds from the index.
- Good, because no build, hosting or second syntax enters the repository.
- Good, because the documentation follows the layout rule that the folder checks of the code already hold.
- Bad, because the guides moved, and links to their old paths in issues, pull requests and release notes break, since GitHub does not redirect them.
- Bad, because GitHub offers no sidebar and no search limited to the guides.
- Bad, because until a check holds the names and the layout, only review keeps them.

### Confirmation

`tools/ci/linters/markdown/check-markdown.mjs` refuses emoji and text-art (M2), wrapped paragraphs (M3) and commands that do not exist (M4), and the reviewer rules `docs-in-english` and `guides-name-rules-not-state-them` judge the guides. A rule M5 of the same check, which the owner may add, would hold the names and the layout of `docs/`; until it exists, this record states them.

## More information

The layout draws on Diátaxis, on the [C4 model](https://c4model.com/) for the views of the architecture, and on the style guides of Google and Microsoft for the writing. A documentation site becomes worth its cost only if a public guide for readers is wanted, and then as a separate site.
