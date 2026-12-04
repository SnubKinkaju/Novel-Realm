# Continuous integration

The GitHub Actions workflows of [.github/workflows/](../.github/workflows/) run the checks of the repository on every pull request to `main` and every push to it. Every job reaches the commands of the repository through their mise tasks, as a developer does, and installs its tools from `mise.toml`, so CI and a laptop run the same commands with the same versions; the reviewer rule `workflows-call-mise-tasks` keeps it so. They are adapted from the owner's Adaptive project: an orchestrator that finds what a change touches and runs the gates of each part, one reusable workflow per application, composite setup actions, a per-commit report that never fails, and Dependabot for the actions.

## The workflows

```mermaid
flowchart LR
  event[pull request or push to main] --> changes[Detect changed parts]
  changes --> api[ci-api.yml]
  changes --> mobile[ci-mobile.yml]
  changes --> web[ci-web.yml]
  changes --> images[ci-images.yml]
  changes --> linters[Diff linters]
  changes --> shell[Shell]
  changes --> tooling[Tooling]
  changes --> commits[Commits]
  api --> result[CI result]
  mobile --> result
  web --> result
  images --> result
  linters --> result
  shell --> result
  tooling --> result
  commits --> result
```

| File | Role | Trigger |
|---|---|---|
| `ci.yml` | The orchestrator: detects the changed parts with `dorny/paths-filter`, calls their gates, runs the repository-wide jobs; `CI result` is the one required check | pull request to `main`, push to `main`, by hand |
| `ci-api.yml` | The API: compilation, every test with Testcontainers on the runner's Docker, the OpenAPI contract gate; the breaking changes of the contract as a warning and a comment | called by `ci.yml` |
| `ci-mobile.yml` | The app: detekt, then compilation, unit tests with the Konsist gates and Android Lint, even when detekt failed | called by `ci.yml` |
| `ci-web.yml` | The web client: Prettier, types, ESLint and its structure checks; vitest with coverage; API types, build and bundle budget | called by `ci.yml` |
| `ci-images.yml` | The production images of `docker-compose.yml` build; nothing is pushed, `release.yml` pushes the images of a release | called by `ci.yml` |
| `workflow-security.yml` | zizmor on the workflows and actions, with its online audits | pull request or push touching `.github/` |
| `e2e-web.yml` | Playwright against the development stack, started with a throwaway `.env` | by hand |
| `release.yml` | A release: the next version, the signed APK, the images pushed to GHCR, the tag and the GitHub release, then `deploy.yml` ([DEPLOYMENT.md](DEPLOYMENT.md)) | by hand, on `main` |
| `deploy.yml` | Deploys a release on the server, through its self-hosted runner | called by `release.yml`; by hand, with a tag |

| Job of `ci.yml` | Runs when | Commands | Fails on |
|---|---|---|---|
| API | `apps/api/`, `db/` or the shared files changed | `mise run api:test`; on a pull request, `mise run api:breaking --base <base>` | a compile error or a failing test; the breaking changes only warn |
| Mobile | `apps/mobile/`, the contract, `tools/tasks/_lib/android.sh` | `mise run app:lint`, `mise run app:test` | either task; the reports are kept |
| Web | `apps/web/`, the contract, the web linters | `mise run web:format --check`, `mise run web:lint` with `LINT_BASE`, `mise run web:test`, `mise run web:build` | any of them |
| Images | a Dockerfile, the build files, `docker-compose.yml` | `docker/build-push-action` with `push: false` | an image that does not build |
| Diff linters | every change with a base | `mise run tools:lint --base <base> --head <head>`: the diff checks Weaver declares in `.weaver/project/checks.json`, those whose files the change touches | any of them |
| Shell | scripts, `tools/tasks/`, `.github/`, the shell configuration | `mise run lint:shell --base <base> --head <head>`, `mise run lint:workflows` | ShellCheck, shfmt, jactionlint, zizmor |
| Tooling | `tools/`, `.weaver/` or the shared files | `mise run tools:test` | a failing test |
| Commits | pull requests | `mise run tools:pr-description` on the description, then `mise run tools:commits --base <base> --head <head>` into the job summary and one comment | a description that names the agent which wrote the change; the commits that would fail the per-commit checks are only listed |
| CI result | always | reads the results of every job above | a failed or cancelled gate; a gate skipped because its part did not change passes |

The range is the pull request's base and the merge commit, or the commit before the push and the commit pushed. Every task the workflows call exists in `tools/tasks/`: `mise tasks` lists them.

## Conventions

The workflows and composite actions of `.github/` are judged by Weaver and by the Diff linters job: the `workflows` check of `.weaver/project/checks.json` runs jactionlint, zizmor and `tools/ci/linters/workflows/check-workflows.mjs` on every change to `.github/`, under its `workflows-*` rules, and the reviewer rules `workflows-least-privilege`, `workflows-untrusted-values-as-data`, `workflows-no-bot-commits`, `workflows-main-writes-caches` and `workflows-call-mise-tasks` of `.weaver/llm/rules.json` cover what needs judgment; `mise lint:workflows` runs the two tools on the whole of `.github/`.

## What the owner sets on GitHub

Every job uses the `GITHUB_TOKEN` with the permissions it declares. The one secrets are the release key of the app, which the APK job of `release.yml` reads, and `mise release:setup` sets them ([DEPLOYMENT.md](DEPLOYMENT.md#setting-it-up-once)).

- Branch protection or a ruleset on `main`: require the status check `CI result` (shown as `CI / CI result`) and pull requests. Do not require the review of the code owners while there is a single maintainer: GitHub does not let one approve their own pull request.
- Settings, Actions, General: workflow permissions "Read repository contents", "Allow GitHub Actions to create and approve pull requests" off, and the approval of the workflows of every outside contributor, since the server runs a self-hosted runner; `mise release:setup` sets these three. "Require actions to be pinned to a full-length commit SHA" can be turned on.
- Settings, Code security: Dependabot alerts and Dependabot security updates on. `.github/dependabot.yml` opens weekly version updates for the GitHub Actions only, after a cooldown of 7 days; the Gradle, npm and Docker dependencies get only the security pull requests. Merge Dependabot pull requests with squash: their commit messages carry a body, which the per-commit checks refuse.
- `.github/CODEOWNERS`: replace `OWNER_LOGIN` with the owner's GitHub login, at sign included.

> [!WARNING]
> No workflow has run on GitHub yet. Checked locally: `mise lint:workflows` (jactionlint 2.7.0 with ShellCheck 0.12.0 on the `run:` blocks, zizmor 1.33.1 offline) reports nothing. To confirm on the first run: that `MISE_TASK_RUN_AUTO_INSTALL=false` keeps a task from installing the other tools of `mise.toml`, that `setup-android` accepts its three packages as one input, and the time of the mobile job (40 minutes allowed).
