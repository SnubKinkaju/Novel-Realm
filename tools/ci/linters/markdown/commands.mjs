// M4: every command a guide names exists. Commands are read from code only, inline spans and shell fences, never
// from prose. Checked: `npm run <script>` against the client scripts, `npx <bin>` against the binaries the web client
// lockfile installs, `mise <task>` and `mise run <task>` against the task files of tools/tasks, `node scripts/<file>`
// against the web client files, and `make`, which names nothing since the repository has no Makefile.
// Files are read through `read(path)`, so that a checker can describe any revision of the repository.
import { classify } from './markdown.mjs'

const WEB = 'apps/web'
const TASKS = 'tools/tasks'
// The commands of mise itself: `mise install` is no task of the project.
const MISE_COMMANDS = new Set(['activate', 'doctor', 'env', 'exec', 'help', 'install', 'link', 'ls', 'run', 'settings', 'tasks', 'trust', 'upgrade', 'use', 'version', 'watch', 'where', 'which', 'x'])

const SHELL_FENCES = new Set(['', 'sh', 'bash', 'shell', 'console', 'zsh', 'text'])
const COMMAND =
  /(?:^|[\s;&|(`$])(npm run [\w:.-]+|npm (?:test|start|ci|install)\b|npx (?:--?[\w-]+ )*[@\w/.:-]+|mise (?:run )?[\w:.-]+|make(?: [\w.%-]+)?|node (?:--[\w-]+ \w+ )?(?:\.\/)?scripts\/[\w./-]+)/g

/** The commands named in the code of a Markdown text: [{ line, command }]. */
export function commandsIn(text) {
  return classify(text).flatMap(({ number, line, kind, lang }) => {
    const sources =
      kind === 'code' && SHELL_FENCES.has(lang)
        ? [line.replace(/#.*$/, '')]
        : [...line.matchAll(/(`+)([\s\S]*?)\1/g)].map((span) => span[2])

    return sources.flatMap((source) => [...source.matchAll(COMMAND)].map((match) => ({ line: number, command: match[1].trim() })))
  })
}

/**
 * A checker for one revision: command -> null when it exists, or the reason it does not. `read(path)` returns a
 * repository file at that revision, or null, so a checkout without node_modules gives the same answer.
 */
export function commandChecker(read) {
  const pkg = JSON.parse(read(`${WEB}/package.json`) ?? '{}')
  const lock = JSON.parse(read(`${WEB}/package-lock.json`) ?? '{}')
  const scripts = new Set(Object.keys(pkg.scripts ?? {}))
  const hoisted = Object.entries(lock.packages ?? {}).filter(([path]) => /^node_modules\/(@[^/]+\/)?[^/]+$/.test(path))
  const installed = new Set([
    ...hoisted.flatMap(([, entry]) => Object.keys(entry.bin ?? {})),
    ...Object.keys(pkg.dependencies ?? {}),
    ...Object.keys(pkg.devDependencies ?? {}),
  ])
  const checks = {
    npm: ([subcommand, name]) => {
      if (subcommand === 'run') return scripts.has(name) ? null : `no "${name}" script in ${WEB}/package.json`

      return subcommand === 'test' && !scripts.has('test') ? `no "test" script in ${WEB}/package.json` : null
    },
    npx: (rest) => {
      const name = rest.find((part) => !part.startsWith('-')) ?? ''
      const bare = name.replace(/(.)@[^/@]+$/, '$1')

      if (!installed.has(bare)) return `"${bare}" is not installed: npx would download it`

      return name === bare ? null : `pinned version ${name}: npx would download it`
    },
    mise: ([first, second]) => {
      if (first !== 'run' && MISE_COMMANDS.has(first)) return null

      const task = first === 'run' ? second : first

      if (task === undefined) return null

      const file = `${TASKS}/${task.replaceAll(':', '/')}`

      return read(file) === null ? `no mise task ${task} (no ${file})` : null
    },
    make: () => 'the repository has no Makefile: its commands are mise tasks, listed by `mise tasks`',
    node: (rest) => {
      const script = (rest.at(-1) ?? '').replace(/^\.\//, '')

      return read(`${WEB}/${script}`) === null ? `no ${WEB}/${script}` : null
    },
  }

  return (command) => {
    const [tool, ...rest] = command.split(' ')

    return checks[tool]?.(rest) ?? null
  }
}
