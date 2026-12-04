# Repository tools

This directory contains repository-level tooling grouped by its primary user and execution context.

- `ci/commits/` holds the per-commit checks: `mise dev:hooks` points git at its hooks once per clone, and `commit-lib.sh` lets a commit script preview its commits through the same checks. The rules are listed at the top of `commit-checks.sh`.
- `ci/linters/jvm/` holds the diff checks of the Kotlin and Java projects: the names of files and packages, the layout of the packages, new comments, test counts and assertion candidates. Each one runs from the project it judges, or from the root for those that read every project, and takes `--base <rev> [--head <rev>] [--json]`.
- `ci/linters/markdown/` holds the Markdown gate over the guides: no glyphs, one line per paragraph, and the commands a guide names must exist.
- `tasks/` holds the commands of the repository, the mise tasks that `mise.toml` declares: one executable script per command, in a folder per subject (`tasks/db/backup` is `mise db:backup`), with `#MISE` lines for its description and dependencies and `#USAGE` lines for its arguments. What several tasks share sits in `tasks/_lib/` and their tests in `tasks/_test/`, neither executable, so that mise lists neither as a task.
- `weaver/` contains the checks that [Weaver](../.weaver/settings.json) runs at the end of an agent's task, where they are more than a command of the project: `checks/` holds one script per check, `warnings/` what a check says right after a tool call, on the files of that call alone, `lib/` what they share, and `test/` their tests. Each check is declared with its rules and its commands in `.weaver/project/checks.json`.

`mise tools:test` runs the tests of all of them, and `mise tasks` lists every command.
