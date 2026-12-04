/**
 * Runs the diff checks of `.weaver/project/checks.json` on a range of commits, the way CI and a developer run them:
 * every check whose judge is `diff-check.mjs`, when the range touches one of its `when` globs, with the command and the
 * options Weaver gives it, from its `cwd`, plus `--base` and `--head`. Weaver's declaration stays the one place that
 * names their options.
 *
 *   node tools/tasks/_lib/diff-checks.mjs --base <rev> [--head <rev>]
 *
 * Prints each check's report under its name and exits 1 when one of them fails.
 */
import { spawnSync } from 'node:child_process'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { globToRegExp } from '../../weaver/lib/glob.mjs'

const ROOT = new URL('../../../', import.meta.url).pathname
const CHECKS = join(ROOT, '.weaver/project/checks.json')
const SEPARATOR = '--'

function parseArgs(argv) {
  const value = (flag) => {
    const index = argv.indexOf(flag)

    return index === -1 ? null : argv[index + 1]
  }
  const args = { base: value('--base'), head: value('--head') }

  if (!args.base) {
    console.error('usage: diff-checks.mjs --base <rev> [--head <rev>]')
    process.exit(2)
  }

  return args
}

function changedPaths({ base, head }) {
  const range = head ? [base, head] : [base]
  const run = spawnSync('git', ['-C', ROOT, 'diff', '--name-only', '--no-renames', ...range], { encoding: 'utf8' })

  if (run.status !== 0) throw new Error(`git diff: ${run.stderr.trim()}`)

  return run.stdout.split('\n').filter(Boolean)
}

/** The diff checks of the declaration: their name, folder, command and globs. */
function diffChecks() {
  const declaration = JSON.parse(readFileSync(CHECKS, 'utf8'))

  return Object.entries(declaration)
    .filter(([name, check]) => !name.startsWith('$') && check.judge?.[1]?.endsWith('diff-check.mjs'))
    .map(([name, check]) => ({
      name,
      cwd: join(ROOT, check.cwd ?? '.'),
      command: check.judge.slice(check.judge.indexOf(SEPARATOR) + 1),
      when: (check.when ?? []).map(globToRegExp),
    }))
}

function main() {
  const args = parseArgs(process.argv.slice(2))
  const paths = changedPaths(args)
  const range = ['--base', args.base, ...(args.head ? ['--head', args.head] : [])]
  const failed = []

  for (const check of diffChecks()) {
    if (!paths.some((path) => check.when.some((glob) => glob.test(path)))) continue

    console.log(`\n== ${check.name}`)

    const [program, ...options] = check.command
    const run = spawnSync(program, [...options, ...range], { cwd: check.cwd, stdio: 'inherit' })

    if (run.status !== 0) failed.push(check.name)
  }

  if (failed.length > 0) {
    console.error(`\nFailed: ${failed.join(', ')}`)
    process.exit(1)
  }

  console.log('\nEvery diff check of the change passes.')
}

main()
