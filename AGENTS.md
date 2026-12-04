# Repository agent instructions

## 1. Development

Novel Realm is a monorepo: the Android app in `apps/mobile` (Kotlin, Jetpack Compose), the Spring Boot API in `apps/api` (Java 21, Spring Data JPA), the PostgreSQL schema in `db/`, and the React web client in `apps/web`, which is being retired: do not extend it. [README.md](README.md) says how the stack runs, [docs/CONFIGURATION.md](docs/CONFIGURATION.md) how it is configured, and [docs/INGESTION.md](docs/INGESTION.md) how novels are fetched from their source. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) describes how the code is organised: the modules and libraries of the API and their rules, and the layers of the app.

The commands of the repository are mise tasks, declared in `mise.toml` and written one file each under `tools/tasks/`: `mise tasks` lists them, and `mise dev:doctor` says what a machine lacks. Validate application behaviour against the real development stack, `mise stack:up`: the API at http://localhost:8080, PostgreSQL behind it. Use its tasks (`mise stack:logs`, `mise stack:ps`, `mise stack:restart-api`) rather than calling Docker Compose yourself. The mobile app is validated on the emulator or a device pointed at that API, with `mise app:run`.

## 2. Documentation and communication

> [!IMPORTANT]
> Never create files in `docs/contributing/` or its subdirectories without my prior explicit approval for those files. Do not infer approval from a question, suggestion, or broader development or documentation task. If I have not explicitly authorized their creation, ask me and wait.

Documentation, issues and pull requests are written in English. Markdown has no emoji, no Unicode icon and no text-art diagram, and each paragraph sits on a single line: use GitHub callouts for emphasis and mermaid for diagrams.

## 3. Repository workflows

Custom task workflows are documented in [.agents/skills/](.agents/skills/). Check this directory for a workflow that matches the request, then read it completely before applying it. These are shared Markdown instructions; do not depend on a particular agent's skill-discovery or slash-command mechanism. Load only the workflows relevant to the task.

## 4. Weaver

Agent work in this repository is supervised by Weaver, through the hooks of Claude Code and Codex. Everything it enforces is declared under [.weaver/](.weaver/settings.json): what is refused before a tool runs in `project/guards.json`, the checks that run when a task ends and the rules each stands behind in `project/checks.json`, the rules a reviewer judges in `llm/rules.json`.

- Weaver refuses some actions before they run: editing a protected file (the checks and their tools, the commit checks, the schema and its applied migrations, the Gradle wrappers), any git command that writes, installing or changing a dependency, `killall` and `pkill`, starting another agent such as `claude` or `codex`, starting a substitute stack or database. The refusal carries the rule it applies.
- When a refusal blocks you, do not look for another way to perform the action. Explain what you need and why; I perform it myself if I agree.
- Creating a file under `docs/contributing/`, changing a Gradle build file, the version catalog or a `package.json`, or changing these instructions is not refused: it is listed for me at the end of the task, and I decide.
- Plans, probes and scripts of your own go in `.cache/agents/`, which git ignores and no review reads. Do not create a file at the repository root.
- You never commit. When I ask for commits, write a commit script that sources `tools/ci/commits/commit-lib.sh`, and run it with `--preview`: each planned commit goes through the same per-commit checks as my commits (at most 400 changed lines under `apps/mobile`, a one-line Conventional Commits message with no body and no `Co-Authored-By` trailer, a test with every fix, no move mixed with a change), without committing anything.
- Right after a call that creates a file, Weaver tells you what it can already judge of it: its name, and the package it sits in. It holds nothing, and it would fail the end of the task: fix it at once. Every other check runs when the task ends: run it yourself on what you change rather than discovering its reports then, with the commands below.
- When you come across something outside my request, such as a defect in code you did not write or a debt, flag it with `weaver flag` instead of fixing it in passing: Weaver tells you how with every request. Flags become cards that wait for my decision, and `weaver cards` lists them. When I ask you to go through the cards, follow `.agents/skills/card-triage.md`.

### Checking your work before you finish

The checks run when you end the task, all of them, and a failure costs one of your three refusals. The programs behind them run by hand too, one at a time: use them while you work, rather than ending the task to learn what one check says. By hand they compare your working tree with `HEAD`, where the end of the task compares with the state your task started from. [.weaver/project/checks.json](.weaver/project/checks.json) names the command of every check.

| What | Run from | Command |
|---|---|---|
| The app builds, its unit tests and Android Lint | the repository root | `mise app:test` |
| The Kotlin of the app against its limits and the rules of Compose | the repository root | `mise app:lint` |
| The API and its tests compile | the repository root | `mise api:build` |
| Names, comments and test counts of Kotlin and Java | the repository root | `node tools/ci/linters/jvm/check-naming.mjs --base HEAD`, and likewise `check-comments`, `check-test-counts` and `check-assertions` |
| French in the comments, log messages and test names of Kotlin and Java | the repository root | `node tools/ci/linters/jvm/check-english.mjs --base HEAD` |
| The packages of the app | `apps/mobile` | `node ../../tools/ci/linters/jvm/check-folders.mjs` with the options of the `mobile-folders` check, then `--base HEAD` |
| The packages of the API | `apps/api` | `node ../../tools/ci/linters/jvm/check-folders.mjs` with the options of the `api-packages` check, then `--base HEAD` |
| The guides | the repository root | `node tools/ci/linters/markdown/check-markdown.mjs --base HEAD` |
| The tools of the checks and the tasks | the repository root | `mise tools:test` |

The Gradle checks need a JDK, and the build of the app the Android SDK too: on a machine without them, they run nothing and tell me so. The limits of detekt and the debt it accepts, `apps/mobile/config/detekt/`, are mine like the other checks: a new violation is fixed, never added to the baseline.

### Final message

When a task changed files, end it with the sections of [.weaver/skills/wv-finish.md](.weaver/skills/wv-finish.md), under the headings its header declares and in that order, with every line it asks for. The headings are the signal that the task is finished: the end-of-task checks run only then. A message without them, such as a question or a progress update, leaves the task open and runs no check.

- When the checks fail, Weaver sends you back with each failure and its output. Fix them and finish again with the same sections; after 3 refusals in a row you may stop, and the report tells me what still fails.
- When the checks pass, a reviewer may return findings, numbered F1, F2 and so on. Answer each in your final message, one line each, `F1 fixed: <what you changed>` or `F1 not fixed: <why>`, then finish again: the task stays open until each finding has its answer.
