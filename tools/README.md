# Repository tools

This directory contains repository-level tooling grouped by its primary user and execution context.

- `ci/commits/` holds the per-commit checks: `mise dev:hooks` points git at its hooks once per clone, `mise tools:commits` runs them over a range, and `commit-lib.sh` lets a commit script preview its commits through the same checks. The checks are listed, with their codes, at the top of `commit-checks.sh`.
- `ci/linters/jvm/` holds the diff checks of the Kotlin and Java projects: the names of files and packages, the layout of the packages, new comments, test counts and assertion candidates. Each one runs from the project it judges, or from the root for those that read every project, and takes `--base <rev> [--head <rev>] [--json]`.
- `ci/linters/markdown/` holds the Markdown gate over the guides, which the `markdown` check runs under its rules `no-glyphs-in-markdown`, `one-line-per-paragraph` and `guide-commands-exist`.
- `ci/linters/web/`, `ci/linters/shell/` and `ci/linters/workflows/` hold the diff checks of the web site, of the shell scripts and of the GitHub Actions workflows, behind the Weaver checks `web-naming`, `web-folders`, `web-ast-grep` and the other `web-*` diff checks, `shell` and `workflows`. The owner installs them ([docs/CI.md](../docs/CI.md#what-the-owner-sets-on-github)).
- `tasks/` holds the commands of the repository, the mise tasks that `mise.toml` declares: one executable script per command, in a folder per subject (`tasks/db/backup` is `mise db:backup`), with `#MISE` lines for its description and dependencies and `#USAGE` lines for its arguments. What several tasks share sits in `tasks/_lib/` and their bats tests in `tasks/_test/`, neither executable, so that mise lists neither as a task. The scripts follow the `shell` check and the `shell-*` reviewer rules of Weaver, under `.weaver/`.
- `weaver/` contains the checks that [Weaver](../.weaver/settings.json) runs at the end of an agent's task, where they are more than a command of the project: `checks/` holds one script per check, `warnings/` what a check says right after a tool call, on the files of that call alone, `lib/` what they share, and `test/` their tests. Each check is declared with its rules and its commands in `.weaver/project/checks.json`.

`mise tools:test` runs the tests of all of them, and `mise tasks` lists every command.
