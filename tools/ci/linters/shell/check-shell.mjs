#!/usr/bin/env node
/**
 * The shell scripts of a change, against the rules of the `shell` check of `.weaver/project/checks.json`. Three judges in one pass, so that Weaver and CI
 * read one result:
 *
 * - ShellCheck, with the optional checks `.shellcheckrc` enables: every finding on a line the change adds (SC-<code>);
 * - shfmt, with the options of `.editorconfig`: a changed script that shfmt would rewrite (F1);
 * - the layout rules neither tool sees (S1 to S12), read by the small scanner below.
 *
 * A shell script is a `*.sh`, `*.bash` or `*.bats` file, or a file without extension whose first line is a bash or sh
 * shebang; `gradlew` and `node_modules/` are not ours. A rule about a whole file (S1, S2, S7) fails on a new file and is
 * listed for review on a modified one, so that touching one line of an old script never forces its rewrite.
 *
 *   node tools/ci/linters/shell/check-shell.mjs --base <rev> [--head <rev>] [--json]
 *   node tools/ci/linters/shell/check-shell.mjs --all [--json]
 *
 * Prints `RULE<TAB>file:line<TAB>message` lines, or `{ failures, review }` with --json, and exits 1 on a failure.
 */
import { spawnSync } from 'node:child_process'
import { existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'

const MAX_BUFFER = 256 * 1024 * 1024
const MAX_COLUMNS = 120
const MAX_FUNCTION_LINES = 40
const MAX_DENSE_LINES = 15
const CONFIG_FILES = ['.shellcheckrc', '.editorconfig']
const SHELL_EXTENSION = /\.(sh|bash|bats)$/
const SHELL_SHEBANG = /^#!\s*\/(?:usr\/)?bin\/(?:env\s+(?:-S\s+)?)?(?:ba)?sh\b/
const NOT_OURS = /(^|\/)(gradlew|node_modules\/.*)$/
const CLOSER = /^(fi|done|esac|\})(\s|;|\||&|>|<|$)/
const MAY_FOLLOW_CLOSER = /^(fi|done|esac|\}|else|elif|;;|;&|\)|then|do)\b|^[)}]/
const FUNCTION_START = /^\s*(?:function\s+)?([A-Za-z_][\w:.-]*)\s*\(\)\s*\{/
const BANNER = /^\s*#\s*[-=#*_~]{4,}/
const ENVIRONMENT_NAMES = new Set(['PATH', 'HOME', 'IFS', 'LC_ALL', 'LANG', 'TMPDIR', 'PWD', 'OLDPWD', 'SECONDS', 'REPLY'])
// Lowercase names a script reads without setting them, because its runner sets them: mise's `usage` flags and
// arguments, and the variables of a bats `run`.
const RUNNER_NAMES = /^(usage_\w+|_)$/
const BATS_NAMES = new Set(['status', 'output', 'lines', 'stderr', 'stderr_lines'])
const NAME = '[a-z_][a-z0-9_]*'


function git(args) {
  const run = spawnSync('git', ['-c', 'core.quotePath=false', ...args], {
    encoding: 'utf8',
    maxBuffer: MAX_BUFFER,
    env: { ...process.env, GIT_OPTIONAL_LOCKS: '0' },
  })

  if (run.status !== 0) throw new Error(`git ${args.join(' ')}: ${run.stderr.trim()}`)

  return run.stdout
}

function readAt(head, path) {
  if (head) return git(['show', `${head}:${path}`])

  return readFileSync(path, 'utf8')
}

function isShellScript(path, text) {
  if (NOT_OURS.test(path)) return false
  if (SHELL_EXTENSION.test(path)) return true
  if (/\.[A-Za-z0-9]+$/.test(path)) return false

  return SHELL_SHEBANG.test(text.split('\n', 1)[0])
}

function isExecutable(path, head, text) {
  if (head) return git(['ls-tree', head, '--', path]).startsWith('100755')
  if (existsSync(path)) return (statSync(path).mode & 0o111) !== 0

  return text.startsWith('#!')
}

/** Every changed path with its status and the new-side lines it adds; all lines of every script with --all. */
function changedFiles(args) {
  if (args.all) {
    return git(['ls-files', '-z'])
      .split('\0')
      .filter(Boolean)
      .map((path) => ({ path, status: 'A', added: null }))
  }

  const range = args.head ? [args.base, args.head] : [args.base]
  const files = new Map()

  for (const line of git(['diff', '--name-status', '--no-renames', ...range]).split('\n').filter(Boolean)) {
    const [status, path] = line.split('\t')

    if (status !== 'D') files.set(path, { path, status: status[0], added: new Set() })
  }

  if (!args.head) {
    for (const path of git(['ls-files', '--others', '--exclude-standard']).split('\n').filter(Boolean)) {
      files.set(path, { path, status: 'A', added: null })
    }
  }

  let current = null

  for (const line of git(['diff', '-U0', '--no-renames', '--no-color', ...range]).split('\n')) {
    if (line.startsWith('+++ ')) current = files.get(line.slice(6)) ?? null

    const hunk = /^@@ -\S+ \+(\d+)(?:,(\d+))? @@/.exec(line)

    if (hunk && current?.added) {
      const start = Number(hunk[1])
      const count = hunk[2] === undefined ? 1 : Number(hunk[2])

      for (let number = start; number < start + count; number++) current.added.add(number)
    }
  }

  return [...files.values()]
}


/**
 * For each line, whether it starts inside a string, a here-document or an embedded program, and its code with the
 * strings and comments blanked out. Good enough for layout rules; ShellCheck stays the judge of meaning.
 */
function scan(text) {
  const lines = text.split('\n')
  const result = []
  let quote = null
  let heredoc = null

  for (const raw of lines) {
    const startsInside = quote !== null || heredoc !== null

    if (heredoc !== null) {
      if ((heredoc.strip ? raw.replace(/^\t+/, '') : raw) === heredoc.word) heredoc = null
      result.push({ raw, code: '', startsInside, comment: false })
      continue
    }

    let code = ''
    let comment = false
    let pendingHeredoc = null

    for (let index = 0; index < raw.length; index++) {
      const char = raw[index]

      if (quote === "'") {
        if (char === "'") quote = null
        code += ' '
        continue
      }

      if (quote === '"') {
        if (char === '\\') {
          code += '  '
          index++
        } else {
          if (char === '"') quote = null
          code += ' '
        }
        continue
      }

      if (char === '\\') {
        code += '  '
        index++
        continue
      }

      if (char === "'" || char === '"') {
        quote = char
        code += ' '
        continue
      }

      if (char === '#' && (index === 0 || /[\s;|&(]/.test(raw[index - 1]))) {
        comment = code.trim() === ''
        break
      }

      const here = /^<<(-?)\s*(['"]?)([A-Za-z_][\w]*)\2/.exec(raw.slice(index))

      if (here && raw[index + 2] !== '<') {
        pendingHeredoc = { strip: here[1] === '-', word: here[3] }
        code += raw.slice(index, index + here[0].length)
        index += here[0].length - 1
        continue
      }

      code += char
    }

    if (pendingHeredoc) heredoc = pendingHeredoc
    result.push({ raw, code, startsInside, comment })
  }

  return result
}

function functionsOf(scanned) {
  const functions = []

  scanned.forEach((line, index) => {
    if (line.startsInside) return

    const start = FUNCTION_START.exec(line.code)

    if (!start) return

    const indent = /^\s*/.exec(line.raw)[0]
    let end = index

    if (!/\}\s*$/.test(line.code.trim()) || line.code.trim().endsWith('{')) {
      end = scanned.findIndex((other, at) => at > index && !other.startsInside && other.raw.startsWith(`${indent}}`))
    }

    functions.push({ name: start[1], start: index + 1, end: end === -1 ? scanned.length : end + 1 })
  })

  return functions
}


function lineRules(path, scanned, functions, report) {
  let dense = 0
  let denseStart = 1

  scanned.forEach((line, index) => {
    const number = index + 1
    const trimmed = line.code.trim()
    const isMetadata = /^#(MISE|USAGE)\b/.test(line.raw)

    if (line.raw.length > MAX_COLUMNS && !isMetadata && !/https?:\/\//.test(line.raw)) {
      report('S6', number, `${line.raw.length} columns, limit ${MAX_COLUMNS}: split the command, or put the text in a variable`)
    }

    if (BANNER.test(line.raw) && !line.startsInside) report('S8', number, 'a comment banner: a blank line and a plain comment say the same')

    if (!line.startsInside && trimmed !== '') {
      const joined = /;(?![;&])\s*(?!then\b|do\b|\}|$|;)\S/.exec(trimmed)

      if (joined && !/^\s*for\s*\(\(/.test(trimmed) && !/\(\(.*;.*\)\)/.test(trimmed)) {
        report('S5', number, 'two commands on one line: one command per line')
      }
    }

    if (!line.startsInside && CLOSER.test(trimmed) && index > 0) {
      const next = scanned[index + 1]

      if (next && next.raw.trim() !== '' && !next.startsInside && !MAY_FOLLOW_CLOSER.test(next.raw.trim())) {
        report('S4', number + 1, `no blank line after the block that ends on line ${number}`)
      }
    }

    if (line.raw.trim() === '' || line.startsInside) {
      dense = 0
      denseStart = number + 1
    } else if (!line.comment) {
      dense++
      if (dense === MAX_DENSE_LINES + 1) report('S11', denseStart, `more than ${MAX_DENSE_LINES} lines without a blank line between ideas`)
    }

    namingRule(trimmed, number, functions, report)
  })
}

function namingRule(code, number, functions, report) {
  const constant = /^(?:readonly|declare\s+-[a-zA-Z]*r[a-zA-Z]*)\s+([A-Za-z_]\w*)=/.exec(code)

  if (constant && constant[1] !== constant[1].toUpperCase()) {
    report('S9', number, `the constant ${constant[1]} is named in UPPER_SNAKE_CASE`)
    return
  }

  const assignment = /^([A-Z][A-Z0-9_]*)=\S*(\s|$)/.exec(code)
  const isPrefix = assignment && code.slice(assignment[0].length).trim() !== ''
  const inFunction = functions.some((fn) => number > fn.start && number < fn.end)

  if (assignment && !isPrefix && !ENVIRONMENT_NAMES.has(assignment[1]) && !inFunction) {
    report('S9', number, `${assignment[1]} is in UPPER_SNAKE_CASE but neither readonly nor exported: name it in lower_snake_case`)
  }

  const fn = FUNCTION_START.exec(code)

  if (fn && !/^[a-z_][a-z0-9_]*(::[a-z0-9_]+)*$/.test(fn[1])) report('S9', number, `the function ${fn[1]} is named in lower_snake_case`)
}

/** The text of a line where a `$name` expands: single-quoted strings, `$'...'` strings and the comment taken out. */
function expandingText(raw) {
  let text = ''
  let double = false

  for (let index = 0; index < raw.length; index++) {
    const char = raw[index]

    if (char === '\\') {
      index++
      continue
    }

    if (char === '"') double = !double

    if (!double && char === "'") {
      const close = raw.indexOf("'", index + 1)

      if (close === -1) break
      index = close
      continue
    }

    if (!double && char === '#' && (index === 0 || /[\s;|&(]/.test(raw[index - 1]))) break

    text += char
  }

  return text
}

/** The lowercase names a file sets: assigned, declared, or filled by for, read, mapfile, getopts or printf -v. */
function namesSetIn(scanned) {
  const set = new Set()
  const add = (name) => {
    if (new RegExp(`^${NAME}$`).test(name)) set.add(name)
  }

  for (const line of scanned) {
    const code = line.code

    for (const match of code.matchAll(new RegExp(`(?:^|[\\s;&|(])(${NAME})(?:\\[[^\\]]*\\])?\\+?=`, 'g'))) add(match[1])
    for (const match of code.matchAll(new RegExp(`\\(\\(\\s*(${NAME})\\s*[-+*/]?=`, 'g'))) add(match[1])
    for (const match of code.matchAll(new RegExp(`\\bfor\\s+(${NAME})\\s+in\\b`, 'g'))) add(match[1])
    for (const match of code.matchAll(new RegExp(`\\b(?:printf\\s+-v|getopts\\s+\\S+)\\s+(${NAME})`, 'g'))) add(match[1])

    const declared = /\b(?:local|declare|readonly|export|typeset)((?:\s+[^\s;&|]+)+)/.exec(code)

    if (declared) for (const word of declared[1].trim().split(/\s+/)) if (!word.startsWith('-')) add(word.split('=')[0])

    const filled = /\b(?:read|mapfile|readarray)((?:\s+[^\s;&|<>)]+)+)/.exec(code)

    if (filled) for (const word of filled[1].trim().split(/\s+/)) if (!word.startsWith('-')) add(word)
  }

  return set
}

// S12: a lowercase name is the script's own. One that a script reads and never sets comes from somewhere the reader
// cannot see, such as a sourced library, whose values are readonly UPPER_SNAKE_CASE constants instead.
function ownVariablesRule(path, scanned, report) {
  const own = namesSetIn(scanned)
  const isBats = path.endsWith('.bats')

  scanned.forEach((line, index) => {
    if (line.startsInside) return

    const seen = new Set()

    for (const match of expandingText(line.raw).matchAll(new RegExp(`\\$\\{?[#!]?(${NAME})`, 'g'))) {
      const name = match[1]

      if (own.has(name) || seen.has(name) || RUNNER_NAMES.test(name) || (isBats && BATS_NAMES.has(name))) continue
      seen.add(name)
      report('S12', index + 1, `${name} is read but never set in this file: a value a sourced library provides is a readonly UPPER_SNAKE_CASE constant`)
    }
  })
}

function functionRules(scanned, functions, report) {
  for (const fn of functions) {
    const length = fn.end - fn.start + 1

    if (length > MAX_FUNCTION_LINES) {
      report('S3', fn.start, `the function ${fn.name} is ${length} lines, limit ${MAX_FUNCTION_LINES}: split it into named steps`)
    }

    let above = fn.start - 2

    while (above >= 0 && scanned[above].comment) above--

    if (above >= 0 && scanned[above].raw.trim() !== '' && !scanned[above].raw.trimEnd().endsWith('{')) {
      report('S4', fn.start, `no blank line before the function ${fn.name} and its comment`)
    }

    const locals = new Set()

    for (let number = fn.start + 1; number < fn.end; number++) {
      const code = scanned[number - 1].code.trim()
      const declared = /^(?:local|declare|readonly)(?:\s+-\w+)*\s+(.+)$/.exec(code)

      if (declared) {
        for (const word of declared[1].split(/\s+/)) locals.add(word.split('=')[0])
        continue
      }

      const assigned = /^([a-z_][a-z0-9_]*)(?:\[[^\]]*\])?\+?=/.exec(code)
      const value = assigned ? code.slice(code.indexOf('=') + 1) : ''
      const isPrefix = /^[^\s($]\S*\s+[A-Za-z_]/.test(value)

      if (assigned && !locals.has(assigned[1]) && !isPrefix) {
        report('S10', number, `${assigned[1]} is set in ${fn.name} without \`local\`: declare it local, or name the global it is`)
      }
    }
  }
}

function fileRules(path, scanned, functions, executable, report) {
  const lines = scanned.map((line) => line.raw)
  const isLibrary = !lines[0]?.startsWith('#!')
  const firstBody = isLibrary ? 0 : 1
  const header = lines.slice(firstBody).find((line) => !/^#(MISE|USAGE)\b/.test(line))
  const hasDescription = lines.slice(firstBody).some((line) => /^#MISE description=/.test(line))

  if (!hasDescription && !/^# \S/.test(header ?? '')) {
    report('S1', firstBody + 1, 'no header comment: the first lines say what the file does, and how it is run or sourced')
  }

  if (isLibrary) {
    if (executable) report('S7', 1, 'a library is sourced, never run: it has no shebang and is not executable')
    return
  }

  // bats runs each `@test` under its own errexit and calls the tests itself: a test file has no strict mode and no main.
  if (path.endsWith('.bats')) return

  const commands = scanned.filter((line) => !line.startsInside && line.code.trim() !== '')
  const onlyExec = commands.length === 1 && /^exec\s/.test(commands[0].code.trim())
  const first = commands[0]?.code.trim() ?? ''
  const strict = /^set -euo pipefail$/.test(first)
  const explained = /^set -uo pipefail$/.test(first) && /#\s*\S/.test(commands[0].raw.replace(/^[^#]*/, ''))

  if (!onlyExec && !strict && !explained) {
    report('S7', lines.indexOf(commands[0]?.raw) + 1 || 1, 'the first command is `set -euo pipefail`, or `set -uo pipefail` with a comment saying why errexit is off')
  }

  const helpers = functions.filter((fn) => fn.name !== 'main')
  const last = commands.at(-1)?.raw.trim() ?? ''

  if (helpers.length > 0 && (!functions.some((fn) => fn.name === 'main') || !/^main "\$@"$/.test(last))) {
    report('S2', functions[0].start, 'a script with functions defines `main` and ends with `main "$@"`')
  }
}


function tool(name) {
  const onPath = spawnSync(name, ['--version'], { encoding: 'utf8' })

  if (onPath.status === 0) return name

  const mise = spawnSync('mise', ['which', name], { encoding: 'utf8' })

  return mise.status === 0 ? mise.stdout.trim() : null
}

/** The scripts and the configuration as they are at head, in a folder of their own, so that both tools read them. */
function snapshot(head, scripts) {
  if (!head) return { root: process.cwd(), cleanup: () => {} }

  const root = mkdtempSync(join(tmpdir(), 'check-shell-'))
  const sourced = git(['ls-tree', '-r', '--name-only', head]).split('\n').filter((path) => /\.sh$/.test(path) && !NOT_OURS.test(path))

  for (const path of new Set([...CONFIG_FILES, ...sourced, ...scripts])) {
    const text = spawnSync('git', ['show', `${head}:${path}`], { encoding: 'utf8', maxBuffer: MAX_BUFFER })

    if (text.status !== 0) continue
    mkdirSync(dirname(join(root, path)), { recursive: true })
    writeFileSync(join(root, path), text.stdout)
  }

  return { root, cleanup: () => rmSync(root, { recursive: true, force: true }) }
}

function shellcheckFindings(binary, root, scripts) {
  const run = spawnSync(binary, ['--format=json1', ...scripts], { cwd: root, encoding: 'utf8', maxBuffer: MAX_BUFFER })
  const parsed = JSON.parse(run.stdout || '{"comments":[]}')

  return parsed.comments.map((comment) => ({ file: comment.file, line: comment.line, code: comment.code, message: comment.message }))
}

function unformatted(binary, root, scripts) {
  const run = spawnSync(binary, ['--list', ...scripts], { cwd: root, encoding: 'utf8', maxBuffer: MAX_BUFFER })

  return new Set(run.stdout.split('\n').filter(Boolean))
}


function parseArgs(argv) {
  const args = { base: null, head: null, json: false, all: false }

  for (let index = 0; index < argv.length; index++) {
    if (argv[index] === '--base') args.base = argv[++index]
    else if (argv[index] === '--head') args.head = argv[++index]
    else if (argv[index] === '--json') args.json = true
    else if (argv[index] === '--all') args.all = true
  }

  if (!args.all && !args.base) {
    console.error('usage: check-shell.mjs --base <rev> [--head <rev>] [--json] | --all [--json]')
    process.exit(2)
  }

  return args
}

function main() {
  const args = parseArgs(process.argv.slice(2))
  const failures = []
  const review = []
  const scripts = []
  const byPath = new Map()

  for (const file of changedFiles(args)) {
    let text

    try {
      text = readAt(args.head, file.path)
    } catch {
      continue
    }

    if (!isShellScript(file.path, text)) continue
    scripts.push(file.path)
    byPath.set(file.path, file)

    const isAdded = (line) => file.added === null || file.added.has(line)
    const report = (rule, line, message) => {
      if (isAdded(line)) failures.push({ rule, file: file.path, line, message })
    }
    const reportWhole = (rule, line, message) => (file.status === 'A' ? failures : review).push({ rule, file: file.path, line, message })
    const scanned = scan(text)
    const functions = functionsOf(scanned)

    lineRules(file.path, scanned, functions, report)
    ownVariablesRule(file.path, scanned, report)
    // S10 is for the reviewer: a function may set a global on purpose, which a scanner cannot tell from an oversight.
    functionRules(scanned, functions, (rule, line, message) => {
      if (rule !== 'S10') report(rule, line, message)
      else if (isAdded(line)) review.push({ rule, file: file.path, line, message })
    })
    fileRules(file.path, scanned, functions, isExecutable(file.path, args.head, text), reportWhole)
  }

  if (scripts.length > 0) {
    const shellcheck = tool('shellcheck')
    const shfmt = tool('shfmt')
    const { root, cleanup } = snapshot(args.head, scripts)

    try {
      if (shellcheck) {
        for (const finding of shellcheckFindings(shellcheck, root, scripts)) {
          const file = byPath.get(finding.file)

          if (file && (file.added === null || file.added.has(finding.line))) {
            failures.push({ rule: `SC-${finding.code}`, file: finding.file, line: finding.line, message: `SC${finding.code}: ${finding.message}` })
          }
        }
      } else {
        review.push({ rule: 'T0', file: scripts[0], message: 'shellcheck is not installed (mise install): the scripts were not checked by it' })
      }

      if (shfmt) {
        for (const path of unformatted(shfmt, root, scripts)) {
          failures.push({ rule: 'F1', file: path, line: 1, message: 'not formatted: mise format:shell rewrites it' })
        }
      } else {
        review.push({ rule: 'T0', file: scripts[0], message: 'shfmt is not installed (mise install): the layout was not checked by it' })
      }
    } finally {
      cleanup()
    }
  }

  if (args.json) {
    console.log(JSON.stringify({ failures, review }))
  } else {
    for (const finding of [...failures, ...review]) console.log(`${finding.rule}\t${finding.file}:${finding.line ?? 1}\t${finding.message}`)
  }

  process.exit(failures.length > 0 ? 1 : 0)
}

main()
