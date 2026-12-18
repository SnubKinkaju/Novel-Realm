#!/usr/bin/env bash
# Scenarios for the per-commit checks and for the refusal of an agent's ref updates, run in a throwaway repository
# with the real hooks and the real .gitattributes. Usage: bash tools/ci/commits/test/run.sh
set -uo pipefail # errexit off: a scenario that fails is counted, and the next one runs

export LC_ALL=C GIT_OPTIONAL_LOCKS=0
unset GIT_INDEX_FILE GIT_DIR GIT_WORK_TREE BASH_ENV

COMMITS_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
readonly COMMITS_DIR
REPOSITORY_ROOT=$(cd -- "$COMMITS_DIR/../../.." && pwd)
readonly REPOSITORY_ROOT
# A pid that no real process has, for the agent of the fake process trees: Linux gives none over 4194304.
readonly AGENT_PID=5000001
# The three projects of the repository, as the fixtures lay them out.
readonly WEB=apps/web
readonly PROBE=$WEB/src/features/probe
readonly KOTLIN=apps/mobile/app/src/main/java/com/novelrealm/mobile
readonly JAVA=apps/api/src/main/java/com/novelrealm

# The throwaway repository, the fake /proc trees and the fake home, made by create_sandbox; the first commit; the count
# of failed scenarios.
repo=''
proc_root=''
home=''
base=''
failures=0

# fake_process <tree> <pid> <comm> <exe> <parent pid> writes a process into one of the fake /proc trees.
fake_process() {
  local tree=$1
  local pid=$2
  local comm=$3
  local exe=$4
  local parent=$5
  local dir="$proc_root/$tree/$pid"

  mkdir -p "$dir"
  printf '%s (%s) S %s 0 0 0\n' "$pid" "$comm" "$parent" > "$dir/stat"
  printf '%s\n' "$comm" > "$dir/comm"
  ln -s "$exe" "$dir/exe"
}

# The commits these scenarios make are the owner's, whoever runs the suite: the reference-transaction hook tells an
# agent from the owner by the processes above git, and GATES_PROC_ROOT, honoured for a repository under /tmp, describes
# this shell as a process with no agent above it. The two other trees put an agent above it.
create_sandbox() {
  repo=$(mktemp -d /tmp/commit-checks.XXXXXX)
  proc_root=$(mktemp -d /tmp/commit-checks-proc.XXXXXX)
  home=$(mktemp -d /tmp/commit-checks-home.XXXXXX)
  trap 'rm -rf -- "$repo" "$proc_root" "$home"' EXIT

  fake_process owner "$$" bash /usr/bin/bash 1
  fake_process claude "$$" bash /usr/bin/bash "$AGENT_PID"
  fake_process claude "$AGENT_PID" claude /home/u/.local/share/claude/versions/2.1.284 1
  fake_process codex "$$" bash /usr/bin/bash "$AGENT_PID"
  fake_process codex "$AGENT_PID" codex /home/u/.codex/bin/codex 1
  export GATES_PROC_ROOT=$proc_root/owner
}

create_repository() {
  cd "$repo" || exit 1
  git init -q -b main
  git config user.name Test
  git config user.email test@example.com
  git config core.hooksPath "$COMMITS_DIR/git-hooks"
  cp "$REPOSITORY_ROOT/.gitattributes" .gitattributes

  mkdir -p "$WEB/src/lib" "$PROBE" "$WEB/__tests__/support" "$KOTLIN" "$JAVA" docs
  printf 'export const a = 1\n' > "$WEB/src/lib/a.ts"
  printf "import { a } from '../../lib/a'\n\nexport const b = a + 1\n" > "$PROBE/mod.ts"
  printf 'export const stub = {}\n' > "$WEB/__tests__/support/stub-api.ts"
  printf '{}\n' > "$WEB/package-lock.json"
  printf 'package com.novelrealm.mobile\n\nclass NovelRealmApp\n' > "$KOTLIN/NovelRealmApp.kt"
  printf 'package com.novelrealm;\n\nclass NovelRealmApplication {}\n' > "$JAVA/NovelRealmApplication.java"
  printf '# Guide\n' > docs/GUIDE.md

  git add -A
  git commit -q --no-verify -m 'chore: initial'
  base=$(git rev-parse HEAD)
}

reset_state() {
  git checkout -q main
  git reset -q --hard "$base"
  git clean -qfd
}

# lines <count> [typescript|kotlin|java] prints that many lines of code, TypeScript by default.
lines() {
  local count=$1
  local language=${2:-typescript}
  local format index

  case $language in
    kotlin) format='val value%d = %d\n' ;;
    java) format='int value%d = %d;\n' ;;
    *) format='export const value%d = %d\n' ;;
  esac

  for ((index = 1; index <= count; index++)); do
    # shellcheck disable=SC2059 # the format is one of the three above
    printf "$format" "$index" "$index"
  done
}

# expect <label> <pass|block> <command...> runs the command and counts a failure when it does not end as expected.
expect() {
  local label=$1
  local want=$2
  local got=pass

  shift 2
  "$@" > /dev/null 2>&1 || got=block

  if [[ $got == "$want" ]]; then
    printf 'ok    %s\n' "$label"
  else
    printf 'FAIL  %s: want %s, got %s\n' "$label" "$want" "$got"
    failures=$((failures + 1))
  fi
}

# stage_probe <file under apps/web> <content> stages one file over the first commit.
stage_probe() {
  local file=$1
  local content=$2

  reset_state
  mkdir -p "$(dirname -- "$WEB/$file")"
  printf '%s\n' "$content" > "$WEB/$file"
  git add -A "$WEB"
}

# P1: at most 400 changed lines under apps/mobile and under apps/web, generated files excluded.
test_p1_size() {
  reset_state
  lines 450 kotlin > "$KOTLIN/Big.kt"
  git add -A
  expect 'P1 450 lines in the app' block git commit -q -m 'feat(mobile): add a big file'

  reset_state
  lines 390 kotlin > "$KOTLIN/Medium.kt"
  git add -A
  expect 'P1 390 lines in the app' pass git commit -q -m 'feat(mobile): add a medium file'

  reset_state
  lines 5000 >> "$WEB/package-lock.json"
  git add -A
  expect 'P1 5000 lines in a lockfile (generated)' pass git commit -q -m 'chore(web): bump the lockfile'

  reset_state
  lines 450 java > "$JAVA/Big.java"
  git add -A
  expect 'P1 450 lines in the API, outside the clients' pass git commit -q -m 'feat(api): add a big class'

  reset_state
  mkdir -p apps/mobile/app/src/test/snapshots
  lines 900 > apps/mobile/app/src/a.snap
  git add -A
  expect 'P1 900 lines of test snapshots (generated)' pass git commit -q -m 'test(mobile): record the snapshots'
}

test_p1_web_client() {
  reset_state
  lines 450 > "$WEB/src/lib/big.ts"
  git add -A
  expect 'P1 450 lines in the web client' block git commit -q -m 'feat(web): add a big file'

  reset_state
  lines 300 > "$WEB/src/lib/half.ts"
  lines 300 kotlin > "$KOTLIN/Half.kt"
  git add -A
  expect 'P1 300 lines in each client' pass git commit -q -m 'feat: add a file to each client'

  reset_state
  mkdir -p "$WEB/src/lib/api"
  lines 900 > "$WEB/src/lib/api/schema.d.ts"
  git add -A
  expect 'P1 900 lines of generated API types' pass git commit -q -m 'feat(web): generate the API types'
}

# P3: the Conventional Commits header.
test_p3_header() {
  local staged long_header

  reset_state
  printf 'export const c = 1\n' > "$PROBE/c.ts"
  git add -A
  expect 'P3 "Update stuff"' block git commit -q -m 'Update stuff'

  staged=$(git diff --cached --name-only)
  expect 'P3 the refused commit leaves the index staged' pass test -n "$staged"
  expect 'P3 capitalized subject' block git commit -q -m 'feat: Add x'
  expect 'P3 unknown type' block git commit -q -m 'remove: drop the old script'
  expect 'P3 uppercase scope' block git commit -q -m 'feat(Web): x'

  long_header="feat(web): $(printf 'word %.0s' {1..20})"
  expect 'P3 header over 100 characters' block git commit -q -m "$long_header"
  expect 'P3 subject ending with a period' block git commit -q -m 'feat(web): add c.'
  expect 'P3 acronym at the start of the subject' pass git commit -q -m 'feat: JWT refresh'

  printf 'export const d = 1\n' > "$PROBE/d.ts"
  git add -A
  expect 'P3 a part counter' block git commit -q -m 'refactor(web): remove the reader (2/7)'
  expect 'P3 a part counter in brackets' block git commit -q -m 'refactor(web): remove the reader [2/7]'
  expect 'P3 a part counter in words' block git commit -q -m 'refactor(web): remove the reader (2 of 7)'
  expect 'P3 a numbered part' block git commit -q -m 'refactor(web): remove the reader, part 2'
  expect 'P3 a fraction that counts no part' pass git commit -q -m 'feat(reader): keep the 16/9 covers'
}

# P3: one line, and trailers only.
test_p3_body() {
  reset_state
  printf 'export const c = 1\n' > "$PROBE/c.ts"
  git add -A
  expect 'P3 a body' block git commit -q -m 'feat(web): add c' -m 'Because the reader needed it.'
  expect 'P3 a trailer alone' pass git commit -q -m 'feat(web): add c' -m 'Refs: #12'

  reset_state
  printf 'export const d = 1\n' > "$PROBE/d.ts"
  git add -A
  expect 'P3 a BREAKING CHANGE footer' pass \
    git commit -q -m 'feat(web)!: drop the old prop' -m 'BREAKING CHANGE: the prop is gone'

  reset_state
  printf 'export const e = 1\n' > "$PROBE/e.ts"
  git add -A
  expect 'P3 a body under a trailer' block \
    git commit -q -m 'feat(web): add e' -m 'Refs: #12' -m 'And the long story of why.'
  expect 'P3 a Co-Authored-By trailer' block \
    git commit -q -m 'feat(web): add e' -m 'Co-Authored-By: Someone <someone@example.com>'
  expect 'P3 a lowercase co-authored-by trailer' block \
    git commit -q -m 'feat(web): add e' -m 'co-authored-by: someone <someone@example.com>'
  expect 'P3 a session trailer' block \
    git commit -q -m 'feat(web): add e' -m 'Claude-Session: https://claude.ai/code/session_0123'
  expect 'P3 a trailer that links to an agent session' block \
    git commit -q -m 'feat(web): add e' -m 'Refs: https://claude.ai/code/session_0123'
  expect 'P3 the one-line commit that follows' pass git commit -q -m 'feat(web): add e'
}

# describe <description> runs the check of a pull request description on it.
describe() {
  local description=$1

  printf '%s\n' "$description" | bash "$COMMITS_DIR/pr-description.sh"
}

# The description of a pull request names no agent either.
test_pr_description() {
  expect 'PR a description without mention' pass describe $'## Summary\n\nOffer the update, as Claude-like apps do.'
  expect 'PR a Generated with line' block \
    describe $'## Summary\n\nOffer the update.\n\nGenerated with [Claude Code](https://claude.com/claude-code)'
  expect 'PR a session link alone' block describe $'Offer the update.\n\nhttps://claude.ai/code/session_0123'
  expect 'PR a Co-Authored-By line' block describe $'Offer the update.\n\nCo-Authored-By: Codex <codex@example.com>'
}

# P8: move then change.
test_p8_moves() {
  local moved=$WEB/src/features/moved

  reset_state
  mkdir -p "$moved"
  git mv "$PROBE/mod.ts" "$moved/mod.ts"
  expect 'P8 pure move' pass git commit -q -m 'refactor(web): move a module'

  reset_state
  mkdir -p "$moved"
  git mv "$PROBE/mod.ts" "$moved/mod.ts"
  sed -i "s#'../../lib/a'#'@/lib/a'#" "$moved/mod.ts"
  git add -A
  expect 'P8 move with an import path change' pass git commit -q -m 'refactor(web): move a module and fix its import'

  reset_state
  mkdir -p "$moved"
  git mv "$PROBE/mod.ts" "$moved/mod.ts"
  printf '\nexport const extra = 1\n' >> "$moved/mod.ts"
  git add -A
  expect 'P8 move with a code change' block git commit -q -m 'refactor(web): move a module and change it'
}

# Q7: a fix commit includes a test, or declares an exemption.
test_q7_fix_test() {
  local exemption='Test-exempt: visual alignment only, no behavior to assert'

  reset_state
  printf 'export const a = 2\n' > "$WEB/src/lib/a.ts"
  git add -A
  expect 'Q7 fix without a test' block git commit -q -m 'fix(web): correct a'

  printf 'export const stub = { a: 2 }\n' > "$WEB/__tests__/support/stub-api.ts"
  git add -A
  expect 'Q7 fix touching only a test support file' block git commit -q -m 'fix(web): correct a'

  mkdir -p "$WEB/__tests__/unit/features/probe"
  printf "it('a', () => { expect(1).toBe(1) })\n" > "$WEB/__tests__/unit/features/probe/a.test.ts"
  git add -A
  expect 'Q7 fix with a test' pass git commit -q -m 'fix(web): correct a'

  reset_state
  printf 'export const a = 2\n' > "$WEB/src/lib/a.ts"
  git add -A
  expect 'Q7 fix with a Test-exempt trailer' pass git commit -q -m 'fix(web): align the card' -m "$exemption"

  reset_state
  printf 'export const a = 2\n' > "$WEB/src/lib/a.ts"
  git add -A
  expect 'Q7 Test-exempt reason too short' block git commit -q -m 'fix(web): align the card' -m 'Test-exempt: css'
}

# expect_probe <label> <pass|block> <file under apps/mobile> <content> [<message>] commits one staged file.
expect_probe() {
  local label=$1
  local want=$2
  local file=$3
  local content=$4
  local message=${5:-feat(web): h}

  stage_probe "$file" "$content"
  expect "$label" "$want" git commit -q -m "$message"
}

# H1: a lint or ast-grep suppression names its rule and gives a reason.
test_h1_suppressions() {
  local file=src/features/probe/h.ts

  expect_probe 'H1 bare eslint-disable-next-line' block "$file" '// eslint-disable-next-line'
  expect_probe 'H1 blanket file disable' block "$file" '/* eslint-disable */'
  expect_probe 'H1 rule without a reason' block "$file" '// eslint-disable-next-line no-console'
  expect_probe 'H1 rule and reason' pass "$file" '// eslint-disable-next-line no-console -- the probe logs on purpose'
  expect_probe 'H1 JSX blanket disable' block src/features/probe/h.tsx \
    'const a = <div>{/* eslint-disable-next-line */}</div>'
  expect_probe 'H1 prose mentioning eslint-disable' pass "$file" '// we never use eslint-disable here'
  expect_probe 'H1 blanket ast-grep-ignore' block "$file" '// ast-grep-ignore'
  expect_probe 'H1 ast-grep-ignore without a reason' block "$file" '// ast-grep-ignore: d6-no-plain-error'
  expect_probe 'H1 ast-grep-ignore with a rule and a reason' pass "$file" \
    '// ast-grep-ignore: d6-no-plain-error -- invariant of the bootstrap'
}

# H3 and H4: no type-check, coverage, formatting or duplication escape on an added line.
test_h3_h4_suppressions() {
  local file=src/features/probe/h.ts
  local test_file=__tests__/unit/features/probe/h.test.ts

  expect_probe 'H3 @ts-ignore' block "$file" '// @ts-ignore'
  expect_probe 'H3 @ts-nocheck' block "$file" '// @ts-nocheck'
  expect_probe 'H3 @ts-expect-error in src' block "$file" '// @ts-expect-error the type is refused'
  expect_probe 'H3 @ts-expect-error with a description in __tests__' pass "$test_file" \
    '// @ts-expect-error the type is refused' 'test(web): h'
  expect_probe 'H3 @ts-expect-error without a description' block "$test_file" '// @ts-expect-error' 'test(web): h'
  expect_probe 'H4 v8 ignore' block "$file" '/* v8 ignore next */'
  expect_probe 'H4 istanbul ignore' block "$file" '/* istanbul ignore else */'
  expect_probe 'H4 prettier-ignore' block "$file" '// prettier-ignore'
  expect_probe 'H4 jscpd:ignore-start' block "$file" '// jscpd:ignore-start'

  reset_state
  # shellcheck disable=SC2016 # the backticks are Markdown, written as they are
  printf 'Never write `@ts-ignore`.\n' >> docs/GUIDE.md
  git add -A
  expect 'H3 pattern in Markdown is out of scope' pass git commit -q -m 'docs: mention ts-ignore'

  reset_state
  mkdir -p tools/weaver/checks
  printf '// @ts-ignore\n' > tools/weaver/checks/probe.mjs
  git add -A
  expect 'H3 pattern in the tooling of the checks is out of scope' pass \
    git commit -q -m 'chore: name a pattern in a check'
}

# commit.sh-style staging: the staged blob is checked, not the working tree.
test_staged_blobs() {
  local blob

  reset_state
  blob=$(printf '// @ts-nocheck\nexport const a = 1\n' | git hash-object -w --stdin)
  git update-index --cacheinfo "100644,$blob,$WEB/src/lib/a.ts"
  expect 'staged blob with @ts-nocheck, clean working tree' block git commit -q -m 'feat(web): staged via cacheinfo'

  reset_state
  printf '// @ts-nocheck\n' >> "$WEB/src/lib/a.ts"
  blob=$(printf 'export const a = 1\nexport {}\n' | git hash-object -w --stdin)
  git update-index --cacheinfo "100644,$blob,$WEB/src/lib/a.ts"
  expect 'dirty working tree, clean staged blob' pass git commit -q -m 'feat(web): staged via cacheinfo'
}

# Partial commits and commit -a use a temporary index that the hooks read; an amended commit is judged whole.
test_partial_commits_and_amend() {
  reset_state
  printf 'export const a = 3\n' > "$WEB/src/lib/a.ts"
  printf '// @ts-ignore\n' >> "$PROBE/mod.ts"
  expect 'commit -- one clean path while another is dirty' pass \
    git commit -q -m 'feat(web): only a' -- "$WEB/src/lib/a.ts"
  expect 'commit -a including the dirty path' block git commit -q -a -m 'feat(web): all'

  reset_state
  lines 300 > "$PROBE/first.ts"
  git add -A
  git commit -q -m 'feat(web): first 300 lines'
  lines 200 > "$PROBE/second.ts"
  git add -A
  expect 'amend bringing the commit to 500 lines' block git commit -q --amend --no-edit
}

# Concluding a merge skips the diff checks: the merged commits are checked on their own.
test_merge() {
  reset_state
  git switch -q -c side
  lines 450 > "$PROBE/side.ts"
  git add -A
  git commit -q --no-verify -m 'feat(web): side'

  git switch -q main
  printf 'A main change.\n' >> docs/GUIDE.md
  git commit -q --no-verify -am 'docs: main change'
  git merge -q --no-ff --no-commit side > /dev/null 2>&1
  expect 'conclude a 450-line merge' pass git commit -q -m "Merge branch 'side'"

  git reset -q --hard "$base"
  git branch -q -D side
}

# Commit-script preview: every planned commit is checked; nothing is committed or staged.
test_preview() {
  local head

  reset_state
  printf 'export const p = 1\n' > "$PROBE/p1.ts"
  printf 'export const q = 1\n' > "$PROBE/p2.ts"

  # Expanded on purpose: the plan names the library and the files of this run.
  cat > plan.sh << EOF
source "$COMMITS_DIR/commit-lib.sh"
gates_begin "\$@"
git add -- $PROBE/p1.ts
gates_commit 'feat(web): add p1'
git add -- $PROBE/p2.ts
gates_commit "\${SECOND_MESSAGE:-feat(web): add p2}"
gates_end
EOF

  expect 'preview of two compliant commits' pass bash plan.sh --preview
  expect 'preview with a fix commit without a test' block \
    env SECOND_MESSAGE='fix(web): add p2' bash plan.sh --preview

  head=$(git rev-parse HEAD)
  expect 'the preview committed nothing' pass test "$head" = "$base"
  expect 'the preview staged nothing' pass git diff --cached --quiet
}

# Agents never write to git: a ref update with an agent above git is refused, whichever command made it.
test_agent_refusal() {
  local claude=$proc_root/claude
  local codex=$proc_root/codex
  local refs refs_after refusal

  reset_state
  printf 'export const a = 4\n' > "$WEB/src/lib/a.ts"
  refs=$(git for-each-ref)

  expect 'an agent: update-ref' block env GATES_PROC_ROOT="$claude" git update-ref refs/heads/agent "$base"
  expect 'an agent: commit' block env GATES_PROC_ROOT="$claude" git commit -q -am 'feat(web): change a'
  expect 'an agent: stash' block env GATES_PROC_ROOT="$claude" git stash

  refs_after=$(git for-each-ref)
  expect 'the refusals moved no ref' pass test "$refs_after" = "$refs"
  expect 'the refusals left the working tree as it was' pass grep -q 'a = 4' "$WEB/src/lib/a.ts"

  refusal=$(env GATES_PROC_ROOT="$claude" git update-ref refs/heads/agent "$base" 2>&1)
  expect 'the refusal names the ref and says that the user commits' pass \
    grep -q 'Agents never write to git.*refs/heads/agent.*the user commits' <<< "$refusal"
  expect 'the Codex agent' block env GATES_PROC_ROOT="$codex" CODEX_CI=1 git update-ref refs/heads/agent "$base"
  expect "the owner's own command in Codex" pass \
    env GATES_PROC_ROOT="$codex" CODEX_CI= git update-ref refs/heads/owner "$base"

  git update-ref -d refs/heads/owner
}

# A reviewer of Weaver works in a copy of the repository under the cache, where it may commit.
test_review_copy() {
  local claude=$proc_root/claude
  local copy=$home/.cache/weaver/review/probe-1

  git init -q -b main "$copy"
  git -C "$copy" config user.name Test
  git -C "$copy" config user.email test@example.com
  git -C "$copy" config core.hooksPath "$COMMITS_DIR/git-hooks"

  expect 'an agent in a copy that is not under the cache' block \
    env -u XDG_CACHE_HOME HOME="$home/elsewhere" GATES_PROC_ROOT="$claude" \
    git -C "$copy" commit -q --allow-empty -m 'chore: review'
  expect 'an agent in a review copy under ~/.cache' pass \
    env -u XDG_CACHE_HOME HOME="$home" GATES_PROC_ROOT="$claude" \
    git -C "$copy" commit -q --allow-empty -m 'chore: review'
  expect 'an agent in a review copy under XDG_CACHE_HOME' pass \
    env XDG_CACHE_HOME="$home/.cache" HOME="$home/elsewhere" GATES_PROC_ROOT="$claude" \
    git -C "$copy" commit -q --allow-empty -m 'chore: review again'
}

# Q7 and P8 on the Kotlin app: a JUnit test counts, a move to another package may change its package line and imports.
test_kotlin() {
  local tests=apps/mobile/app/src/test/java/com/novelrealm/mobile/data
  local body=$'val b = 1\nval c = 2\nval d = 3\nval e = 4\nval f = 5\n'

  reset_state
  mkdir -p "$KOTLIN/data" "$tests"
  printf 'package com.novelrealm.mobile.data\n\nval a = 2\n' > "$KOTLIN/data/A.kt"
  printf 'class ATest\n' > "$tests/ATest.kt"
  git add -A
  expect 'Q7 Kotlin fix with a JUnit test' pass git commit -q -m 'fix(mobile): correct a'

  mkdir -p "$KOTLIN/ui"
  git mv "$KOTLIN/data/A.kt" "$KOTLIN/ui/A.kt"
  printf 'package com.novelrealm.mobile.ui\n\nimport com.novelrealm.mobile.data.B\n\nval a = 2\n' > "$KOTLIN/ui/A.kt"
  git add -A
  expect 'P8 Kotlin move with its package and imports' pass git commit -q -m 'refactor(mobile): move a'

  printf 'package com.novelrealm.mobile.ui\n\n%sval a = 2\n' "$body" > "$KOTLIN/ui/A.kt"
  git add -A
  git commit -q --no-verify -m 'test: grow a'

  git mv "$KOTLIN/ui/A.kt" "$KOTLIN/A.kt"
  printf 'package com.novelrealm.mobile\n\n%sval a = 3\n' "$body" > "$KOTLIN/A.kt"
  git add -A
  expect 'P8 Kotlin move with a code change' block git commit -q -m 'refactor(mobile): move a again'
}

# The fake /proc of this suite is read for a repository under /tmp only: elsewhere it cannot hide an agent.
test_actor_overlay() {
  local overlay

  # shellcheck source=../actor.sh
  source "$COMMITS_DIR/actor.sh"

  overlay=$(actor_test_overlay "$repo/.git")
  expect 'GATES_PROC_ROOT under /tmp' pass test "$overlay" = "$proc_root/owner"

  overlay=$(actor_test_overlay /usr)
  expect 'GATES_PROC_ROOT outside /tmp' pass test -z "$overlay"
}

same() {
  # shellcheck disable=SC2312 # the two outputs are compared: a failure on either side shows as a difference
  cmp -s <(printf '%s' "$1" | normalize_imports x.ts) <(printf '%s' "$2" | normalize_imports x.ts)
}

differ() {
  ! same "$@"
}

# The import normalization of P8, taken from commit-checks.sh without running it; it reads COMMITS_DIR.
load_normalize_imports() {
  # shellcheck source=/dev/null disable=SC2312 # a failed extraction leaves normalize_imports undefined: the cases fail
  source <(sed -n '/^normalize_imports()/,/^}/p' "$COMMITS_DIR/commit-checks.sh")
}

# Sources that normalize_imports makes equal: the same code under other import paths.
test_normalize_same() {
  local nl=$'\n'

  expect 'normalize: specifier change' pass \
    same "import { a } from '../a'${nl}const x = a${nl}" "import { a } from '@/lib/a'${nl}const x = a${nl}"
  expect 'normalize: re-wrapped by Prettier' pass \
    same "import { alpha, beta } from '../a'${nl}" \
    "import {${nl}  alpha,${nl}  beta,${nl}} from '@/features/some/long/path/a'${nl}"
  expect 'normalize: re-ordered imports' pass \
    same "import { a } from '../a'${nl}import { b } from '../b'${nl}f(a, b)${nl}" \
    "import { b } from '@/b'${nl}import { a } from '@/a'${nl}f(a, b)${nl}"
  expect 'normalize: vi.mock path' pass \
    same "vi.mock('../api', () => ({}))${nl}" "vi.mock('@/lib/api', () => ({}))${nl}"
}

# Sources that normalize_imports keeps apart: a change beyond the import paths.
test_normalize_differ() {
  local nl=$'\n'

  expect 'normalize: renamed binding' pass \
    differ "import { a } from '../a'${nl}const x = a${nl}" "import { a as b } from '@/a'${nl}const x = b${nl}"
  expect 'normalize: code change' pass \
    differ "import { a } from '../a'${nl}const x = a${nl}" "import { a } from '@/a'${nl}const x = a + 1${nl}"
  expect 'normalize: new import' pass \
    differ "import { a } from '../a'${nl}" "import { a } from '@/a'${nl}import { b } from '@/b'${nl}"
}

main() {
  create_sandbox
  create_repository

  test_p1_size
  test_p1_web_client
  test_p3_header
  test_p3_body
  test_pr_description
  test_p8_moves
  test_q7_fix_test
  test_h1_suppressions
  test_h3_h4_suppressions

  test_staged_blobs
  test_partial_commits_and_amend
  test_merge
  test_preview

  test_agent_refusal
  test_review_copy
  test_kotlin
  test_actor_overlay

  load_normalize_imports
  test_normalize_same
  test_normalize_differ

  printf '\n%d failure(s)\n' "$failures"
  ((failures == 0))
}

main "$@"
