#!/usr/bin/env bash
# Scenarios for the per-commit checks and for the refusal of an agent's ref updates, run in a throwaway repository
# with the real hooks and the real .gitattributes. Usage: bash tools/ci/commits/test/run.sh
set -u
export LC_ALL=C GIT_OPTIONAL_LOCKS=0
unset GIT_INDEX_FILE GIT_DIR GIT_WORK_TREE BASH_ENV

here=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
root=$(cd -- "$here/../../.." && pwd)
repo=$(mktemp -d /tmp/commit-checks.XXXXXX)
proc_root=$(mktemp -d /tmp/commit-checks-proc.XXXXXX)
home=$(mktemp -d /tmp/commit-checks-home.XXXXXX)
trap 'rm -rf -- "$repo" "$proc_root" "$home"' EXIT

fake_process() { # fake_process <actor> <pid> <comm> <exe> <parent pid>
  mkdir -p "$proc_root/$1/$2"
  printf '%s (%s) S %s 0 0 0\n' "$2" "$3" "$5" > "$proc_root/$1/$2/stat"
  printf '%s\n' "$3" > "$proc_root/$1/$2/comm"
  ln -s "$4" "$proc_root/$1/$2/exe"
}

# The commits these scenarios make are the owner's, whoever runs the suite: the reference-transaction hook tells an
# agent from the owner by the processes above git, and GATES_PROC_ROOT, honoured for a repository under /tmp, describes
# this shell as a process with no agent above it. The two other trees put an agent above it, under a pid that no real
# process has: Linux gives none over 4194304.
agent_pid=5000001
fake_process owner "$$" bash /usr/bin/bash 1
fake_process claude "$$" bash /usr/bin/bash "$agent_pid"
fake_process claude "$agent_pid" claude /home/u/.local/share/claude/versions/2.1.284 1
fake_process codex "$$" bash /usr/bin/bash "$agent_pid"
fake_process codex "$agent_pid" codex /home/u/.codex/bin/codex 1
export GATES_PROC_ROOT=$proc_root/owner
failures=0
probe=apps/mobile/src/features/probe

cd "$repo" || exit 1
git init -q -b main
git config user.name Test
git config user.email test@example.com
git config core.hooksPath "$here/git-hooks"
cp "$root/.gitattributes" .gitattributes
mkdir -p apps/mobile/src/lib "$probe" apps/mobile/__tests__/unit/features/probe docs/contributing services/talos/src services/talos/tests platform/api/tests
printf 'export const a = 1\n' > apps/mobile/src/lib/a.ts
printf "import { a } from '../../lib/a'\n\nexport const b = a + 1\n" > "$probe/mod.ts"
printf '{}\n' > apps/mobile/package-lock.json
printf '# Frontend conventions\n' > docs/contributing/frontend-conventions.md
printf 'x = 1\n' > services/talos/src/cli.py
: > platform/api/tests/conftest.py
git add -A
git commit -q --no-verify -m 'chore: initial'
base=$(git rev-parse HEAD)

reset_state() {
  git checkout -q main
  git reset -q --hard "$base"
  git clean -qfd
}

lines() {
  local count=$1 index

  for ((index = 1; index <= count; index++)); do printf 'export const value%d = %d\n' "$index" "$index"; done
}

expect() { # expect <label> <pass|block> <command...>
  local label=$1 want=$2 got=pass
  shift 2

  "$@" >/dev/null 2>&1 || got=block

  if [[ $got == "$want" ]]; then
    printf 'ok    %s\n' "$label"
  else
    printf 'FAIL  %s: want %s, got %s\n' "$label" "$want" "$got"
    failures=$((failures + 1))
  fi
}

stage_probe() { # stage_probe <file under apps/mobile> <content>
  reset_state
  mkdir -p "$(dirname -- "apps/mobile/$1")"
  printf '%s\n' "$2" > "apps/mobile/$1"
  git add -A apps/mobile
}

# P1: at most 400 changed lines under apps/mobile, generated files excluded
reset_state; lines 450 > "$probe/big.ts"; git add -A
expect 'P1 450 lines in the client' block git commit -q -m 'feat(client): add a big file'
reset_state; lines 390 > "$probe/ok.ts"; git add -A
expect 'P1 390 lines in the client' pass git commit -q -m 'feat(client): add a medium file'
reset_state; lines 5000 >> apps/mobile/package-lock.json; git add -A
expect 'P1 5000 lines in a lockfile (generated)' pass git commit -q -m 'chore(client): bump the lockfile'
reset_state; mkdir -p services/talos/src/big; lines 450 > services/talos/src/big/big.py; git add -A
expect 'P1 450 lines outside the client' pass git commit -q -m 'feat(talos): add a big module'
reset_state; mkdir -p apps/mobile/app/src/test/snapshots; lines 900 > apps/mobile/app/src/a.snap; git add -A
expect 'P1 900 lines of test snapshots (generated)' pass git commit -q -m 'test(mobile): record the snapshots'

# P3: Conventional Commits header
reset_state; printf 'export const c = 1\n' > "$probe/c.ts"; git add -A
expect 'P3 "Update stuff"' block git commit -q -m 'Update stuff'
expect 'P3 the refused commit leaves the index staged' pass test -n "$(git diff --cached --name-only)"
expect 'P3 capitalized subject' block git commit -q -m 'feat: Add x'
expect 'P3 unknown type' block git commit -q -m 'remove: drop the old script'
expect 'P3 uppercase scope' block git commit -q -m 'feat(Client): x'
expect 'P3 header over 100 characters' block git commit -q -m "feat(client): $(printf 'word %.0s' {1..20})"
expect 'P3 subject ending with a period' block git commit -q -m 'feat(client): add c.'
expect 'P3 acronym at the start of the subject' pass git commit -q -m 'feat: OEE board'
reset_state; printf 'export const c = 1\n' > "$probe/c.ts"; git add -A
expect 'P3 a body' block git commit -q -m 'feat(client): add c' -m 'Because the ledger needed it.'
expect 'P3 a trailer alone' pass git commit -q -m 'feat(client): add c' -m 'Refs: #12'
reset_state; printf 'export const d = 1\n' > "$probe/d.ts"; git add -A
expect 'P3 a BREAKING CHANGE footer' pass git commit -q -m 'feat(client)!: drop the old prop' -m 'BREAKING CHANGE: the prop is gone'
reset_state; printf 'export const e = 1\n' > "$probe/e.ts"; git add -A
expect 'P3 a body under a trailer' block git commit -q -m 'feat(client): add e' -m 'Refs: #12' -m 'And the long story of why.'
expect 'P3 a Co-Authored-By trailer' block git commit -q -m 'feat(client): add e' -m 'Co-Authored-By: Someone <someone@example.com>'
expect 'P3 a lowercase co-authored-by trailer' block git commit -q -m 'feat(client): add e' -m 'co-authored-by: someone <someone@example.com>'
expect 'P3 the one-line commit that follows' pass git commit -q -m 'feat(client): add e'

# P8: move then change
reset_state; mkdir -p apps/mobile/src/features/moved; git mv "$probe/mod.ts" apps/mobile/src/features/moved/mod.ts
expect 'P8 pure move' pass git commit -q -m 'refactor(client): move a module'
reset_state; mkdir -p apps/mobile/src/features/moved; git mv "$probe/mod.ts" apps/mobile/src/features/moved/mod.ts
sed -i "s#'../../lib/a'#'@/lib/a'#" apps/mobile/src/features/moved/mod.ts; git add -A
expect 'P8 move with an import path change' pass git commit -q -m 'refactor(client): move a module and fix its import'
reset_state; mkdir -p apps/mobile/src/features/moved; git mv "$probe/mod.ts" apps/mobile/src/features/moved/mod.ts
printf '\nexport const extra = 1\n' >> apps/mobile/src/features/moved/mod.ts; git add -A
expect 'P8 move with a code change' block git commit -q -m 'refactor(client): move a module and change it'

# Q7: a fix commit includes a test, or declares an exemption
reset_state; printf 'export const a = 2\n' > apps/mobile/src/lib/a.ts; git add -A
expect 'Q7 fix without a test' block git commit -q -m 'fix(client): correct a'
mkdir -p apps/mobile/__tests__/unit/features/probe; printf "it('a', () => { expect(1).toBe(1) })\n" > apps/mobile/__tests__/unit/features/probe/a.test.ts; git add -A
expect 'Q7 fix with a test' pass git commit -q -m 'fix(client): correct a'
reset_state; printf 'export const a = 2\n' > apps/mobile/src/lib/a.ts; git add -A
expect 'Q7 fix with a Test-exempt trailer' pass git commit -q -m 'fix(client): align the card' -m 'Test-exempt: visual alignment only, no behavior to assert'
reset_state; printf 'export const a = 2\n' > apps/mobile/src/lib/a.ts; git add -A
expect 'Q7 Test-exempt reason too short' block git commit -q -m 'fix(client): align the card' -m 'Test-exempt: css'
reset_state; printf 'x = 2\n' > services/talos/src/cli.py; mkdir -p services/talos/tests; printf 'def test_x(): pass\n' > services/talos/tests/test_cli.py; git add -A
expect 'Q7 Python fix with test_*.py' pass git commit -q -m 'fix(talos): correct the cli'
reset_state; printf 'x = 2\n' > services/talos/src/cli.py; printf 'y = 1\n' >> platform/api/tests/conftest.py; git add -A
expect 'Q7 fix touching only conftest.py' block git commit -q -m 'fix(api): correct the cli'

# H1, H3, H4: suppression patterns on added lines
stage_probe src/features/probe/h.ts '// eslint-disable-next-line'
expect 'H1 bare eslint-disable-next-line' block git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '/* eslint-disable */'
expect 'H1 blanket file disable' block git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '// eslint-disable-next-line no-console'
expect 'H1 rule without a reason' block git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '// eslint-disable-next-line no-console -- the probe logs on purpose'
expect 'H1 rule and reason' pass git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.tsx 'const a = <div>{/* eslint-disable-next-line */}</div>'
expect 'H1 JSX blanket disable' block git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '// we never use eslint-disable here'
expect 'H1 prose mentioning eslint-disable' pass git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '// ast-grep-ignore'
expect 'H1 blanket ast-grep-ignore' block git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '// ast-grep-ignore: d6-no-plain-error'
expect 'H1 ast-grep-ignore without a reason' block git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '// ast-grep-ignore: d6-no-plain-error -- invariant of the bootstrap'
expect 'H1 ast-grep-ignore with a rule and a reason' pass git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '// @ts-ignore'
expect 'H3 @ts-ignore' block git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '// @ts-nocheck'
expect 'H3 @ts-nocheck' block git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '// @ts-expect-error the type is refused'
expect 'H3 @ts-expect-error in src' block git commit -q -m 'feat(client): h'
stage_probe __tests__/unit/features/probe/h.test.ts '// @ts-expect-error the type is refused'
expect 'H3 @ts-expect-error with a description in __tests__' pass git commit -q -m 'test(client): h'
stage_probe __tests__/unit/features/probe/h.test.ts '// @ts-expect-error'
expect 'H3 @ts-expect-error without a description' block git commit -q -m 'test(client): h'
stage_probe src/features/probe/h.ts '/* v8 ignore next */'
expect 'H4 v8 ignore' block git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '/* istanbul ignore else */'
expect 'H4 istanbul ignore' block git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '// prettier-ignore'
expect 'H4 prettier-ignore' block git commit -q -m 'feat(client): h'
stage_probe src/features/probe/h.ts '// jscpd:ignore-start'
expect 'H4 jscpd:ignore-start' block git commit -q -m 'feat(client): h'
reset_state; printf 'Never write `@ts-ignore`.\n' >> docs/contributing/frontend-conventions.md; git add -A
expect 'H3 pattern in Markdown is out of scope' pass git commit -q -m 'docs(contributing): mention ts-ignore'
reset_state; mkdir -p tools/weaver/checks; printf '// @ts-ignore\n' > tools/weaver/checks/probe.mjs; git add -A
expect 'H3 pattern in the tooling of the checks is out of scope' pass git commit -q -m 'chore: name a pattern in a check'

# commit.sh-style staging: the staged blob is checked, not the working tree
reset_state; oid=$(printf '// @ts-nocheck\nexport const a = 1\n' | git hash-object -w --stdin); git update-index --cacheinfo "100644,$oid,apps/mobile/src/lib/a.ts"
expect 'staged blob with @ts-nocheck, clean working tree' block git commit -q -m 'feat(client): staged via cacheinfo'
reset_state; printf '// @ts-nocheck\n' >> apps/mobile/src/lib/a.ts; oid=$(printf 'export const a = 1\nexport {}\n' | git hash-object -w --stdin); git update-index --cacheinfo "100644,$oid,apps/mobile/src/lib/a.ts"
expect 'dirty working tree, clean staged blob' pass git commit -q -m 'feat(client): staged via cacheinfo'

# Partial commits and commit -a use a temporary index that the hooks read
reset_state; printf 'export const a = 3\n' > apps/mobile/src/lib/a.ts; printf '// @ts-ignore\n' >> "$probe/mod.ts"
expect 'commit -- one clean path while another is dirty' pass git commit -q -m 'feat(client): only a' -- apps/mobile/src/lib/a.ts
expect 'commit -a including the dirty path' block git commit -q -a -m 'feat(client): all'

# Amend: the amended commit is judged whole
reset_state; lines 300 > "$probe/first.ts"; git add -A; git commit -q -m 'feat(client): first 300 lines'
lines 200 > "$probe/second.ts"; git add -A
expect 'amend bringing the commit to 500 lines' block git commit -q --amend --no-edit

# Concluding a merge skips the diff checks: the merged commits are checked on their own
reset_state; git switch -q -c side; lines 450 > "$probe/side.ts"; git add -A; git commit -q --no-verify -m 'feat(client): side'
git switch -q main; printf 'y = 2\n' >> services/talos/src/cli.py; git commit -q --no-verify -am 'feat(talos): main change'
git merge -q --no-ff --no-commit side >/dev/null 2>&1
expect 'conclude a 450-line merge' pass git commit -q -m "Merge branch 'side'"
git reset -q --hard "$base"; git branch -q -D side

# Commit-script preview: every planned commit is checked; nothing is committed or staged
reset_state; printf 'export const p = 1\n' > "$probe/p1.ts"; printf 'export const q = 1\n' > "$probe/p2.ts"
cat > plan.sh <<EOF
source "$here/commit-lib.sh"
gates_begin "\$@"
git add -- $probe/p1.ts
gates_commit 'feat(client): add p1'
git add -- $probe/p2.ts
gates_commit "\${SECOND_MESSAGE:-feat(client): add p2}"
gates_end
EOF
expect 'preview of two compliant commits' pass bash plan.sh --preview
expect 'preview with a fix commit without a test' block env SECOND_MESSAGE='fix(client): add p2' bash plan.sh --preview
expect 'the preview committed nothing' pass test "$(git rev-parse HEAD)" = "$base"
expect 'the preview staged nothing' pass git diff --cached --quiet


# Agents never write to git: a ref update with an agent above git is refused, whichever command made it
claude=$proc_root/claude codex=$proc_root/codex
reset_state; printf 'export const a = 4\n' > apps/mobile/src/lib/a.ts
refs=$(git for-each-ref)
expect 'an agent: update-ref' block env GATES_PROC_ROOT="$claude" git update-ref refs/heads/agent "$base"
expect 'an agent: commit' block env GATES_PROC_ROOT="$claude" git commit -q -am 'feat(client): change a'
expect 'an agent: stash' block env GATES_PROC_ROOT="$claude" git stash
expect 'the refusals moved no ref' pass test "$(git for-each-ref)" = "$refs"
expect 'the refusals left the working tree as it was' pass grep -q 'a = 4' apps/mobile/src/lib/a.ts
refusal=$(env GATES_PROC_ROOT="$claude" git update-ref refs/heads/agent "$base" 2>&1)
expect 'the refusal names the ref and says that the user commits' pass grep -q 'Agents never write to git.*refs/heads/agent.*the user commits' <<< "$refusal"
expect 'the Codex agent' block env GATES_PROC_ROOT="$codex" CODEX_CI=1 git update-ref refs/heads/agent "$base"
expect "the owner's own command in Codex" pass env GATES_PROC_ROOT="$codex" CODEX_CI= git update-ref refs/heads/owner "$base"
git update-ref -d refs/heads/owner

# A reviewer of Weaver works in a copy of the repository under the cache, where it may commit
copy=$home/.cache/weaver/review/probe-1
git init -q -b main "$copy"
git -C "$copy" config user.name Test
git -C "$copy" config user.email test@example.com
git -C "$copy" config core.hooksPath "$here/git-hooks"
expect 'an agent in a copy that is not under the cache' block env -u XDG_CACHE_HOME HOME="$home/elsewhere" GATES_PROC_ROOT="$claude" git -C "$copy" commit -q --allow-empty -m 'chore: review'
expect 'an agent in a review copy under ~/.cache' pass env -u XDG_CACHE_HOME HOME="$home" GATES_PROC_ROOT="$claude" git -C "$copy" commit -q --allow-empty -m 'chore: review'
expect 'an agent in a review copy under XDG_CACHE_HOME' pass env XDG_CACHE_HOME="$home/.cache" HOME="$home/elsewhere" GATES_PROC_ROOT="$claude" git -C "$copy" commit -q --allow-empty -m 'chore: review again'

# Q7 and P8 on the Kotlin app: a JUnit test counts, a move to another package may change its package line and imports
kt=apps/mobile/app/src/main/java/com/novelrealm/mobile
reset_state; mkdir -p "$kt/data"; printf 'package com.novelrealm.mobile.data\n\nval a = 2\n' > "$kt/data/A.kt"
mkdir -p apps/mobile/app/src/test/java/com/novelrealm/mobile/data; printf 'class ATest\n' > apps/mobile/app/src/test/java/com/novelrealm/mobile/data/ATest.kt; git add -A
expect 'Q7 Kotlin fix with a JUnit test' pass git commit -q -m 'fix(mobile): correct a'
mkdir -p "$kt/ui"; git mv "$kt/data/A.kt" "$kt/ui/A.kt"
printf 'package com.novelrealm.mobile.ui\n\nimport com.novelrealm.mobile.data.B\n\nval a = 2\n' > "$kt/ui/A.kt"; git add -A
expect 'P8 Kotlin move with its package and imports' pass git commit -q -m 'refactor(mobile): move a'
body=$'val b = 1\nval c = 2\nval d = 3\nval e = 4\nval f = 5\n'
printf 'package com.novelrealm.mobile.ui\n\n%sval a = 2\n' "$body" > "$kt/ui/A.kt"; git add -A; git commit -q --no-verify -m 'test: grow a'
git mv "$kt/ui/A.kt" "$kt/A.kt"; printf 'package com.novelrealm.mobile\n\n%sval a = 3\n' "$body" > "$kt/A.kt"; git add -A
expect 'P8 Kotlin move with a code change' block git commit -q -m 'refactor(mobile): move a again'

# The fake /proc of this suite is read for a repository under /tmp only: elsewhere it cannot hide an agent
# shellcheck source=/dev/null
source "$here/actor.sh"
expect 'GATES_PROC_ROOT under /tmp' pass test "$(actor_test_overlay "$repo/.git")" = "$proc_root/owner"
expect 'GATES_PROC_ROOT outside /tmp' pass test -z "$(actor_test_overlay /usr)"

# Import normalization used by P8
# shellcheck source=/dev/null
source <(sed -n '/^normalize_imports()/,/^}/p' "$here/commit-checks.sh")
same() { cmp -s <(printf '%s' "$1" | normalize_imports x.ts) <(printf '%s' "$2" | normalize_imports x.ts); }
differ() { ! same "$@"; }
expect 'normalize: specifier change' pass same $'import { a } from \'../a\'\nconst x = a\n' $'import { a } from \'@/lib/a\'\nconst x = a\n'
expect 'normalize: re-wrapped by Prettier' pass same $'import { alpha, beta } from \'../a\'\n' $'import {\n  alpha,\n  beta,\n} from \'@/features/some/long/path/a\'\n'
expect 'normalize: re-ordered imports' pass same $'import { a } from \'../a\'\nimport { b } from \'../b\'\nf(a, b)\n' $'import { b } from \'@/b\'\nimport { a } from \'@/a\'\nf(a, b)\n'
expect 'normalize: vi.mock path' pass same $'vi.mock(\'../api\', () => ({}))\n' $'vi.mock(\'@/lib/api\', () => ({}))\n'
expect 'normalize: renamed binding' pass differ $'import { a } from \'../a\'\nconst x = a\n' $'import { a as b } from \'@/a\'\nconst x = b\n'
expect 'normalize: code change' pass differ $'import { a } from \'../a\'\nconst x = a\n' $'import { a } from \'@/a\'\nconst x = a + 1\n'
expect 'normalize: new import' pass differ $'import { a } from \'../a\'\n' $'import { a } from \'@/a\'\nimport { b } from \'@/b\'\n'

printf '\n%d failure(s)\n' "$failures"
((failures == 0))
