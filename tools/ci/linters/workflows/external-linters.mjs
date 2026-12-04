/**
 * jactionlint and zizmor over a copy of `.github/`, as `mise lint:workflows` runs them, their findings in the shape of
 * the diff checks:
 *
 * - jactionlint, the maintained fork of actionlint that accepts `uses: $/...`, with its default profile, offline, and
 *   ShellCheck on the `run:` blocks: `A-<rule id>`, blocking at the level `error`, listed for review below it;
 * - zizmor, offline, with `.github/zizmor.yml` when the copy has one: `Z-<audit>`, every finding blocking.
 *
 * A tool that is not installed, or gives no result it can read, is a `T0` review item: the files were not checked by it.
 */
import { spawnSync } from 'node:child_process'
import { existsSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const MAX_BUFFER = 256 * 1024 * 1024
const JACTIONLINT_FAILURE = 3
// mise reads the versions of `mise.toml` from the folder it runs in: the repository of this linter.
const HERE = dirname(fileURLToPath(import.meta.url))

/** The environment of the tools: none of the variables by which Weaver points git at its own object store. */
function toolEnvironment() {
  const env = { ...process.env }

  for (const name of Object.keys(env).filter((key) => key.startsWith('GIT_'))) delete env[name]

  return env
}

/** The path of a tool: on PATH, else the version of `mise.toml` installed by mise; null when neither has it. */
export function findTool(name) {
  const onPath = spawnSync(name, ['--version'], { encoding: 'utf8' })

  if (onPath.status === 0) return name

  const mise = spawnSync('mise', ['which', name], { cwd: HERE, encoding: 'utf8' })

  return mise.status === 0 ? mise.stdout.trim() : null
}

function parsed(stdout) {
  try {
    return JSON.parse(stdout)
  } catch {
    return null
  }
}

/** `{ findings, error }`, each finding with `blocking`; `root` holds the copy of `.github/` and an empty `.git`. */
export function jactionlintFindings(binary, root, shellcheck) {
  const args = ['--format', 'json', '--no-online', '--no-color', `--shellcheck=${shellcheck ?? ''}`]
  const run = spawnSync(binary, args, { cwd: root, encoding: 'utf8', env: toolEnvironment(), maxBuffer: MAX_BUFFER })
  const result = run.status === JACTIONLINT_FAILURE ? null : parsed(run.stdout)

  if (!Array.isArray(result)) return { findings: [], error: `jactionlint gave no result: ${(run.stderr || run.stdout || String(run.error)).trim()}` }

  return {
    findings: result.map((finding) => ({
      rule: `A-${finding.id ?? finding.kind}`,
      file: finding.filepath,
      line: finding.line,
      message: finding.message,
      blocking: finding.severity === 'error',
    })),
    error: null,
  }
}

function primaryLocation(finding) {
  return finding.locations?.find((location) => location.symbolic?.kind === 'Primary') ?? finding.locations?.[0]
}

/** `{ findings, error }` of zizmor over `root/.github`. */
export function zizmorFindings(binary, root) {
  const config = existsSync(join(root, '.github/zizmor.yml')) ? ['--config', '.github/zizmor.yml'] : []
  const run = spawnSync(binary, ['--offline', '--format', 'json', ...config, '.github'], { cwd: root, encoding: 'utf8', env: toolEnvironment(), maxBuffer: MAX_BUFFER })
  const result = parsed(run.stdout)

  if (!Array.isArray(result)) return { findings: [], error: `zizmor gave no result: ${(run.stderr || String(run.error)).trim().split('\n').at(-1)}` }

  return {
    findings: result
      .filter((finding) => !finding.ignored)
      .map((finding) => {
        const location = primaryLocation(finding)
        const note = location?.symbolic?.annotation

        return {
          rule: `Z-${finding.ident}`,
          file: location?.symbolic?.key?.Local?.verbatim_path ?? '.github',
          line: (location?.concrete?.location?.start_point?.row ?? 0) + 1,
          message: note ? `${finding.desc}: ${note}` : finding.desc,
          blocking: true,
        }
      }),
    error: null,
  }
}
