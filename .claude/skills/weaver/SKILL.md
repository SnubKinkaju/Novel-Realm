---
name: weaver
description: "How to work in this repository under Weaver, which supervises its coding agents: what Weaver does around your calls, its commands and when to use them, and what is the owner’s alone. Read it at the start of a task, when Weaver names cards on files you changed, when the owner names a card, when you find something your task does not settle, before you end a task that changed files, and when Weaver refuses a call or answers in place of a command."
---

<!-- Weaver writes this file with each install and update, from what the project declares: change the project, not this file. -->

# Working under Weaver

Weaver supervises the coding agents of this repository through the hooks of their runtime. It sees each of your tool calls and the files they change, refuses what the project forbids, checks your work when your task ends, may have another agent review it, and keeps for the owner, as cards, what agents find along the way. The owner decides; you work, and you write what you did where the owner reads it. `weaver guide` prints this guide as it stands for this project.

## How a task goes

1. Each request of the owner opens a unit of work: the files your calls change. That is what Weaver checks and reviews, not the rest of the tree.
Attribution covers regular files and respects scripts.scope.exclude. Symlinks and special files are left out; unavailable paths are counted in a hook warning.
If a hook fails, tell the owner and run `weaver doctor`; its message names the journal. A failure at the end of a task is also delivered with the next request or tool result. `weaver status` and `weaver doctor` show hook errors from the last seven days.
2. A guard may refuse a call before it runs, and says why. Do what the reason says, or tell the owner what you need: never go around a guard.
3. After a call that changed files, a check may warn you of what would hold the end of your task: fix it then.
4. When your final message carries the sections of the project, the checks of the project run on your unit of work, then a reviewer may read it. A failure, or a finding, sends you back to work.

## Cards on files you change

After a call changes a file, Weaver injects the open cards on that file, once per card per unit, and stays silent when none match. Read named cards with `weaver cards <number>...`; search with `weaver cards --search <words>` when useful. What a card already says is not to be found again, and your change may settle it.

## While you work

### Hear a check before the end

When your task ends, Weaver runs the checks of the project on what you changed, and a failure sends you back. `weaver check <name>...` runs some of them now, on your unit of work, as the end of the task will, without ending it and without counting as a refusal; `weaver check` alone runs all of them. A check runs after the one it waits for. Run a long one in the background if your runtime can, and go on meanwhile. A check that reads nothing changed since it ran gives its verdict again at the end, without running. An explicit `weaver check` always reruns the selected checks. If Weaver state is read-only, it reports the verdict without recording it and says so.

The checks of this project:

- `mobile-gradle`: runs when a file of `apps/mobile/**/*.kt`, `apps/mobile/**/*.kts`, `apps/mobile/gradle/**`, `apps/mobile/gradle.properties`, `apps/mobile/app/src/**/res/**`, `apps/mobile/app/src/**/AndroidManifest.xml`, `apps/mobile/app/proguard-rules.pro`, `apps/api/openapi.json` changed; it may take up to 25 min.
- `mobile-detekt`: runs when a file of `apps/mobile/**/*.kt`, `apps/mobile/**/*.kts`, `apps/mobile/gradle/libs.versions.toml`, `apps/mobile/config/detekt/**`, `apps/api/openapi.json` changed, after `mobile-gradle`; it may take up to 10 min.
- `api-gradle`: runs when a file of `apps/api/src/**`, `apps/api/build.gradle`, `apps/api/settings.gradle`, `apps/api/gradle/**` changed; it may take up to 15 min.
- `api-contract`: runs when a file of `apps/api/src/main/**`, `apps/api/build.gradle`, `apps/api/openapi.json` changed, after `api-gradle`; it may take up to 15 min.
- `api-breaking`: runs when a file of `apps/api/openapi.json` changed; it may take up to 2 min.
- `mobile-folders`: runs when a file of `apps/mobile/app/src/main/**` changed; it may take up to 5 min.
- `api-packages`: runs when a file of `apps/api/src/main/**` changed; it may take up to 5 min.
- `jvm-naming`: runs when a file of `apps/**/*.kt`, `apps/**/*.kts`, `apps/**/*.java` changed; it may take up to 5 min.
- `jvm-comments`: runs when a file of `apps/**/*.kt`, `apps/**/*.kts`, `apps/**/*.java` changed; it may take up to 5 min.
- `jvm-spacing`: runs when a file of `apps/**/*.kt`, `apps/**/*.java` changed; it may take up to 5 min.
- `jvm-english`: runs when a file of `apps/**/*.kt`, `apps/**/*.kts`, `apps/**/*.java` changed; it may take up to 5 min.
- `jvm-test-counts`: runs when a file of `apps/**/*.kt`, `apps/**/*.kts`, `apps/**/*.java` changed; it may take up to 5 min.
- `mobile-assertions`: runs when a file of `apps/mobile/**/*.kt` changed; it may take up to 5 min.
- `shell`: runs when a file of `**/*.sh`, `**/*.bash`, `**/*.bats`, `tools/tasks/**`, `tools/ci/commits/git-hooks/**`, `.github/scripts/**`, `.shellcheckrc`, `.editorconfig` changed; it may take up to 2 min.
- `web-format`: runs when a file of `apps/web/**` changed; it may take up to 2 min.
- `web-types`: runs when a file of `apps/web/**/*.ts`, `apps/web/**/*.tsx`, `apps/web/**/*.json` changed; it may take up to 20 min.
- `web-lint`: runs when a file of `apps/web/**/*.ts`, `apps/web/**/*.tsx`, `apps/web/eslint/**`, `apps/web/eslint.config.js` changed; it may take up to 20 min.
- `web-lint-rules`: runs when a file of `apps/web/eslint/**`, `apps/web/eslint.config.js`, `apps/web/ast-grep/**` changed; it may take up to 5 min.
- `web-unused`: runs when a file of `apps/web/src/**`, `apps/web/__tests__/**`, `apps/web/scripts/**`, `apps/web/package.json`, `apps/web/knip.jsonc` changed; it may take up to 20 min.
- `web-cycles`: runs when a file of `apps/web/src/**/*.ts`, `apps/web/src/**/*.tsx` changed; it may take up to 20 min.
- `web-tests`: runs when a file of `apps/web/**/*.ts`, `apps/web/**/*.tsx` changed; it may take up to 20 min.
- `web-coverage`: runs when a file of `apps/web/src/**/*.ts`, `apps/web/src/**/*.tsx` changed, after `web-tests`; it may take up to 1 min.
- `web-api-types`: runs when a file of `apps/api/openapi.json`, `apps/web/src/lib/api/schema.d.ts`, `apps/web/scripts/generate-api-types.mjs` changed; it may take up to 5 min.
- `web-build`: runs when a file of `apps/web/src/**`, `apps/web/index.html`, `apps/web/vite.config.ts`, `apps/web/package.json`, `apps/web/package-lock.json`, `apps/web/bundle-budget.json` changed; it may take up to 20 min.
- `web-ast-grep`: runs when a file of `apps/web/src/**`, `apps/web/ast-grep/**` changed; it may take up to 5 min.
- `web-naming`: runs when a file of `apps/web/src/**`, `apps/web/__tests__/**` changed; it may take up to 5 min.
- `web-folders`: runs when a file of `apps/web/src/**` changed; it may take up to 5 min.
- `web-test-counts`: runs when a file of `apps/web/src/**`, `apps/web/__tests__/**` changed; it may take up to 5 min.
- `web-comments`: runs when a file of `apps/web/src/**`, `apps/web/__tests__/**` changed; it may take up to 5 min.
- `web-english`: runs when a file of `apps/web/src/**`, `apps/web/__tests__/**` changed; it may take up to 5 min.
- `web-assertions`: runs when a file of `apps/web/src/**`, `apps/web/__tests__/**` changed; it may take up to 5 min.
- `web-duplication`: runs when a file of `apps/web/src/**/*.ts`, `apps/web/src/**/*.tsx` changed; it may take up to 20 min.
- `markdown`: runs when a file of `**/*.md`, `apps/web/package.json`, `mise.toml`, `tools/tasks/**` changed; it may take up to 5 min.
- `workflows`: runs when a file of `.github/**` changed; it may take up to 2 min.
- `change-scan`: runs on any change; it may take up to 2 min.

### Investigate, fix and document what you find

When you discover a problem, investigate and fix it if it needs no owner decision and lies within your task’s reach, then document it. Flag what you found and did: a defect or a risk in code your task did not write, a debt, a choice that is theirs. Flag it even when the request led you to it, and even when you also speak of it in your final message: that message is read once, and a flag waits until the owner decides. A flag changes no file, so make it in a task that only reads too. Do not flag a matter of taste, what a linter catches, nor what the owner only has to check in your own change.

```text
weaver flag <file>[:<line>] ... <<'EOF'
Seen: what you saw: the fact, not what you conclude from it.
Expected: what you expected instead.
Found: what you were doing, and what alerted you.
Checked: what you verified, and what you did not.
Did: left as it is | worked around | fixed in the task, then anything to add.
Decision: none | owner <the question>
EOF
Each keyword starts a line, once. A field may span lines, and may say that it is unknown. The places are optional.
```

Run the command with your shell tool, as it is written. Weaver takes the call before it runs and answers in its place with the number of the flag: that answer is expected, not a failure, so do not run the command again. Name the flag by its number in your final message. When a problem needs no owner decision and is within your task’s reach, investigate, fix and verify it, then flag it with `Decision: none` and `Did: fixed in the task`, or write investigation and fixed notes on an existing card. If it needs a choice from the owner, write `Decision: owner <the question>` and leave that choice explicit. Missing decisions on older flags are unknown. The writer may suggest a decision only for unknowns; it cannot replace an explicit owner decision.

## When your task is about a card

1. Read it: `weaver cards <number>`.
2. Look at its neighbours: `weaver cards --file <path>` on each of its files, and `weaver cards --search <words>`. One cause is often written on several cards.
3. Investigate, then write on the card what you ran, what you read, and what it shows.
4. When your task is to fix it, fix it, then write on the card what you changed, how you verified it, and what is left.

Write the same on each neighbour your work settled or advanced. A fix is refused on a card where nothing yet says what was looked into: write the investigation first; both may go in one call, in that order. Weaver answers in place of the command, as for a flag.

```text
weaver note <number> confirmed|refuted|unsure <<'EOF'
Ran: what you ran, and what it showed.
Read: what you read without running it.
Shows: what this proves, and what it does not.
EOF

weaver note <number> fixed <<'EOF'
Changed: what you changed, and where.
Verified: how you checked it afterwards, and what that showed.
Left: what is left to do.
EOF

weaver note <number> needs-owner "<question>"
weaver note <number> no-decision "<why no owner decision is needed>"
weaver note <number> deferred "<why it is out of reach>"

The first reports an investigation: confirmed when what the card says is true, refuted when it is not, unsure when you could not tell. The second reports a fix. When you looked into the card and then fixed it, write both, in that order. Each keyword starts a line. A field may span lines, and may say that there is nothing to say. Without a word, a note concludes nothing and is free text.
```

At task end Weaver asks once per unit to resolve actionable cards on files the unit changed and document each with notes. The project sets `cards.resolvePerTask` in `settings.json`: null includes every eligible card without a time box, an integer limits the number, and 0 turns the pass off. Shared claims last one hour and are released at the next end of turn so parallel agents do not take the same work. Raw flags with no owner decision may be included. If a card is out of reach, write `weaver note <number> deferred <reason>` and name it and the reason in your final message; it stays open. Pending owner decisions are left explicit. The same prompt asks for notes on other cards whose files changed. Reading a card, flagging it in this unit, or writing any note (including free text) creates no note hold. Weaver never adds a second card hold in the unit.

## When you end a task

A task that changed files ends with a final message made of these sections, in this order: `## Ta demande`, `## À valider`, `## Trouvé en passant`. How to write them: `.weaver/skills/wv-finish.md`. Their headings tell Weaver the work is finished: only then do the checks run. A message without them, a question or a progress update, leaves the work open.

- When the checks fail, fix each failure, then end again the same way.
- When a reviewer finds points, numbered F1, F2 and so on, fix each one or decide to leave it, and answer each in your final message, one line each: `F1 fixed: <what you changed>`, naming the file when the fix is in another file than the point, or `F1 not fixed: <why>`. Every answer is kept before Weaver decides whether extra work requires another review; that review receives the prior answers.
- The check refusal allowance belongs to the unit across requests. After it is exhausted, unchanged inputs are not checked again: failures are left to the owner and you may stop. An owner request containing #check asks for fresh judgement, or run `weaver check` explicitly. Changed inputs are still judged; they do not reset the allowance. Reports put new validation items first and count previously listed items separately.
- While a command or a watch you sent to the background runs, you may stop without ending the task: your runtime wakes you when it ends.

Reviewers obey the project’s command guards, as the agent does.

When Weaver reports that a later release is installed, tell the owner to run `weaver update` in this project after active agents finish. The notice is given once per session.

## Card changes and closing proposals

Agents and owners may use `weaver cards tie <a> <b> [reason]`, `weaver cards untie <a> <b>`, `weaver cards separate <number>`, `weaver cards reopen <number> [reason]`, `weaver cards retitle <number> <title>`, `weaver cards label <number> <family:value>`, and `weaver cards rewrite <number>` (Markdown on stdin). Every change records its actor. Retitles, labels and rewrites retain their before and after content: inspect it with `weaver cards revisions <number>`, and restore with `weaver cards restore <number> <revision> [reason]`. Reopening starts a new resolution cycle and keeps the previous closing in history.

Codex is the default card writer. It catches up raw flags in bounded batches on requests and at turn end. Use `weaver cards write --batches 4` for deliberate catch-up, and `--retry-failed` only when the cause of failed writing has been addressed. The owner can disable it with `enabled: false` in the writer declaration.
Reviews that finish after their wait, and findings of the final review, are kept as cards even if the original session disappears. A later request or tool result names the cards in additional context. This notice does not add a refusal.
Resolution is uninvestigated, investigated, fixed, refuted, deferred or needs-owner. Use `weaver note <number> needs-owner <question>` for a concrete owner decision; use `weaver note <number> no-decision <reason>` when no owner decision is needed. Investigation alone does not clear an explicit owner question. Fixed means reported fixed. A latest fixed or refuted conclusion on an open card produces a deterministic closing proposal from its notes, including existing notes. It records cause, fix, verification and remaining work. Missing verification says "verification not run" with a warning; the owner can still accept it. Raw flags still wait for the writer.

The list distinguishes actionable cards, unknown decisions, deferred cards, cards needing the owner and proposals for closing. Read the full proposal with `weaver cards <number>`. Only the owner accepts it, with `weaver close <number>`, or supplies a disposition with `weaver close <number> fixed|wontfix|issue|invalid [reason]`. A changed card makes a previously shown proposal stale: read it again before accepting. In `weaver ui`, agents can read, note and label; only the owner closes. The c key accepts a proposal in one gesture and C opens the closing form. Issue bodies expand related problems without local card numbers. After checking the tracker for an interrupted filing, use `weaver cards issue-result <number> <url|not-filed>` to reconcile it before the owner retries closure.

## What is the owner’s

These commands close a card, plug Weaver in or out, or lift its guards: they refuse to run under an agent. `weaver close`, `weaver install`, `weaver uninstall`, `weaver update`, `weaver maintenance`. When one is needed, say so in your final message: the owner runs it.

The configuration of Weaver under `.weaver/`, its state under `.git/weaver/` and the hooks of the runtimes are the owner’s too: describe the change you need instead of making it.

## The guards of this project

- `git-writes` refuses writing `.git/**`, running `git commit`, running `git push`, running `git add`, running `git rm`, running `git reset`, running `git restore`, running `git rebase`, running `git merge`, running `git cherry-pick`, running `git checkout`, running `git switch`, running `git am`, running `git revert`, running `git update-ref`, running `git clean`, running `git stash push`, running `git stash pop`, running `git stash apply`, running `git stash drop`, running `git stash clear`, running `git stash save`, running `git stash branch`, running `git stash store`, running `git config core.hooksPath`: Agents never write to git: no commit, push, add, rm, reset, restore, checkout, switch, rebase, merge, cherry-pick, revert, update-ref, clean, and no stash that writes. Describe the change; the owner commits. Reading git (status, diff, log, show) stays allowed. The git hooks of this repository are not turned off either. When the owner asks for commits, write a commit script that sources `tools/ci/commits/commit-lib.sh` and run it with `--preview`.
- `dependency-changes` refuses running `npm install`, running `npm i`, running `npm add`, running `npm ci`, running `npm clean-install`, running `npm uninstall`, running `npm un`, running `npm update`, running `npm up`, running `npm upgrade`, running `npm remove`, running `npm rm`, running `npm link`, running `npm unlink`, running `npm dedupe`, running `npm prune`, running `npm audit fix`, running `npm pkg set`, running `npm pkg delete`, running `pnpm add`, running `pnpm install`, running `pnpm i`, running `pnpm update`, running `pnpm up`, running `pnpm upgrade`, running `pnpm remove`, running `pnpm rm`, running `pnpm uninstall`, running `pnpm un`, running `pnpm link`, running `pnpm unlink`, running `pnpm import`, running `pnpm dedupe`, running `pnpm prune`, running `pnpm fetch`, running `yarn add`, running `yarn install`, running `yarn upgrade`, running `yarn up`, running `yarn remove`, running `yarn link`, running `yarn unlink`, running `yarn dedupe`, running `yarn import`, running `bun add`, running `bun install`, running `bun i`, running `bun update`, running `bun remove`, running `bun rm`, running `bun link`, running `corepack enable`, running `corepack prepare`, running `corepack install`, running `corepack use`, running `corepack up`, running `npm-check-updates`, running `ncu`, running `install-peerdeps`, running `add-dependencies`, running `syncpack`, running `sdkmanager`, running `gradlew wrapper`, running `gradle wrapper`: Adding, removing or updating a dependency is the owner's action. Say what the dependency is for and what it replaces; the owner runs the install. A change to a Gradle build file or a version catalog is not refused: it is listed for the owner.
- `broad-kills` refuses running `killall`, running `pkill`: Kill a process by its pid. `killall` and `pkill` are refused: other working trees and the development stack run on this machine, and a pattern reaches their processes too.
- `nested-agents` refuses running `claude`, running `codex`, running `claude-code`, running `npx claude`, running `npx codex`, running `npx @anthropic-ai/claude-code`, running `npx @openai/codex`, running `npm exec claude`, running `npm exec codex`, running `npm exec @anthropic-ai/claude-code`, running `npm exec @openai/codex`, running `pnpm dlx claude`, running `pnpm dlx codex`, running `pnpm dlx @anthropic-ai/claude-code`, running `pnpm dlx @openai/codex`, running `bunx claude`, running `bunx codex`, running `bunx @anthropic-ai/claude-code`, running `bunx @openai/codex`: One agent per session: an agent started from another one's shell would work outside every check of this one. Ask the owner to start it in a session of its own.
- `substitute-stacks` refuses running `docker compose -p`, running `docker compose --project-name`, running `docker compose --project-directory`, running `docker-compose -p`, running `docker-compose --project-name`, running `docker-compose --project-directory`, running `initdb`, running `pg_ctl`, running `pg_ctlcluster`, running `postgres -D`: Validate against the running development stack, through its mise tasks (`mise stack:logs`, `mise stack:ps`, `mise stack:restart-api`; `mise tasks` lists them). Starting a substitute, such as a second Compose project, Testcontainers or a disposable database, is the owner's action: ask when the real stack is not enough.
- `protected-files` refuses writing `tools/weaver/**`, writing `tools/ci/commits/**`, writing `tools/ci/linters/markdown/**`, writing `tools/ci/linters/jvm/**`, writing `db/init/**`, writing `db/migrations/**`, writing `db/schema_snapshot.sql`, writing `apps/mobile/gradle/wrapper/**`, writing `apps/mobile/config/detekt/**`, writing `apps/api/gradle/wrapper/**`, writing `.gitattributes`, writing `tools/ci/linters/web/**`, writing `apps/web/eslint/**`, writing `apps/web/eslint.config.js`, writing `apps/web/ast-grep/**`, writing `apps/web/tsconfig*.json`, writing `apps/web/vitest.config.ts`, writing `apps/web/playwright.config.ts`, writing `apps/web/knip.jsonc`, writing `apps/web/.dependency-cruiser.cjs`, writing `apps/web/.jscpd.json`, writing `apps/web/.prettierrc`, writing `apps/web/.prettierignore`, writing `apps/web/bundle-budget.json`, writing `apps/web/scripts/**`, writing `apps/web/src/lib/api/schema.d.ts`, writing `tools/ci/linters/shell/**`, writing `.shellcheckrc`, writing `.editorconfig`, writing `.github/**`: These files hold the rules agents work under and what was already applied: the checks and their configuration (the detekt limits and baseline of the app, and the lint, type, test and bundle configuration of the web client, included), the generated API types of the web client, which only their generator writes, the commit checks, the shell linter and its configuration (`.shellcheckrc`, `.editorconfig`), the CI workflows and the rest of `.github/`, the database schema and its applied migrations, the Gradle wrappers. An agent does not edit them. Describe the change you need and why; the owner makes it.
