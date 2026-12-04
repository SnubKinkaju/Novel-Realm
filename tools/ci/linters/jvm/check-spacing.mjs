#!/usr/bin/env node
/**
 * Blank lines between the steps of the Kotlin and Java sources, so that a function reads as paragraphs rather than one
 * block. A step is a statement that starts at the same indent as the one before it; a blank line goes between two steps
 *
 * - B1 — when the first one closes a block (`}`, `)` or `]`);
 * - when the second one opens a block or leaves (`if`, `for`, `while`, `try`, `do`, `return`, `throw`, and `when` in
 *   Kotlin, `switch` and `synchronized` in Java), or declares a Kotlin function;
 * - when the second one starts a group of Kotlin `val` or `var`;
 * - between the package, the imports and the code.
 *
 * A step keeps its comments and annotations: the blank line goes above them. What continues a statement (`.call()`,
 * `?:`, `else`, `catch`, an operator) and the branches of a `when` or a `switch` are not steps. A failure is a missing
 * blank line next to a line the change adds; `--fix` adds the missing blank lines to the files it is given.
 *
 * Usage, from the root of the repository:
 *
 *   node tools/ci/linters/jvm/check-spacing.mjs --base <rev> [--head <rev>] [--json]
 *   node tools/ci/linters/jvm/check-spacing.mjs --fix <file>...
 */
import { readFileSync, writeFileSync } from 'node:fs'
import { pathToFileURL } from 'node:url'
import { changeSet, parseArgs, readAt, report, scan } from './change-set.mjs'

const SOURCE = /\.(kt|java)$/
// The steps that open a block or leave, per language: Java's `when(...)` is Mockito's, not a keyword.
const CONTROL = {
  kotlin: /^(?:if|for|while|when|try|do|return|throw)\b/,
  java: /^(?:if|for|while|switch|try|do|return|throw|synchronized)\b/,
}
const FUNCTION = /^(?:(?:public|private|protected|internal|override|suspend|inline|operator|infix|tailrec|open|abstract)\s+)*fun\b/
// A Kotlin declaration; Java names its type first, so its declarations are not told from other statements.
const DECLARATION = /^(?:(?:public|private|protected|internal|override|const|lateinit)\s+)*(?:val|var)\b/
// A line that continues the statement above it rather than starting a step.
const CONTINUES = /^(?:[}\])]|else\b|catch\b|finally\b|\.|\?\.|\?:|!!|&&|\|\||->|:|\+|-(?!>)|\*|\/|%|=|\?|\bas\b|\bis\b|\bin\b)/
// The branches of a `when` or a `switch`: they are alternatives, not steps.
const BRANCH = /^(?:case\b|default\s*(?::|->)|else\s*->|[^={}]*\s->(?:\s|$))/
const ANNOTATION = /^@\w/

function section(code) {
  if (/^package\b/.test(code)) return 'package'
  if (/^import\b/.test(code)) return 'import'

  return 'code'
}

function separates(previous, current, language) {
  if (previous.indent !== current.indent || CONTINUES.test(current.code)) return false
  if (BRANCH.test(previous.code) || BRANCH.test(current.code)) return false
  // The previous line opens a block or a list whose items follow it: nothing to separate yet.
  if (/[,({[]$/.test(previous.code)) return false
  if (/^[}\])]/.test(previous.code)) return true
  if (FUNCTION.test(current.code) || CONTROL[language].test(current.code)) return true
  if (current.indent === 0 && section(previous.code) !== section(current.code)) return true

  return language === 'kotlin' && DECLARATION.test(current.code) && !DECLARATION.test(previous.code)
}

/** The first line of a step: the comments and annotations above it, never a line of a string. */
function stepStart(lines, code, index) {
  let start = index

  while (start > 0) {
    const masked = code[start - 1].trim()
    const isComment = masked === '' && lines[start - 1].trim() !== ''

    if (!isComment && !ANNOTATION.test(masked)) break
    start -= 1
  }

  return start
}

/** The missing blank lines of a source: for each, the 0-based line it goes above and the step before it. */
export function missingBlankLines(source, path) {
  const lines = source.split('\n')
  const code = scan(source, path).code.split('\n')
  const language = path.endsWith('.java') ? 'java' : 'kotlin'
  const missing = []
  let previous = null

  code.forEach((line, index) => {
    const trimmed = line.trim()

    if (trimmed === '' || ANNOTATION.test(trimmed)) return

    const current = { index, code: trimmed, indent: line.length - line.trimStart().length }
    const start = stepStart(lines, code, index)
    const gap = lines.slice(previous ? previous.index + 1 : 0, start)

    if (previous && separates(previous, current, language) && !gap.some((value) => value.trim() === '')) {
      missing.push({ above: start, after: previous.index })
    }

    previous = current
  })

  return missing
}

/** The source with its missing blank lines added. */
export function withBlankLines(source, path) {
  const lines = source.split('\n')

  for (const { above } of missingBlankLines(source, path).reverse()) lines.splice(above, 0, '')

  return lines.join('\n')
}

function fix(paths) {
  for (const path of paths.filter((candidate) => SOURCE.test(candidate))) {
    const source = readFileSync(path, 'utf8')
    const fixed = withBlankLines(source, path)

    if (fixed !== source) writeFileSync(path, fixed)
  }
}

function judge(args) {
  const files = changeSet({ ...args, paths: ['.'] }).filter((file) => file.status !== 'D' && SOURCE.test(file.path))
  const failures = []

  for (const file of files) {
    const source = readAt(file.path, args.head)

    if (source === null) continue

    for (const { above, after } of missingBlankLines(source, file.path)) {
      // 1-based: the step that lacks its blank line, and the step above it. Either one added makes it the change's.
      const line = above + 1

      if (!file.added.has(line) && !file.added.has(after + 1)) continue
      failures.push({ rule: 'B1', file: file.path, line, message: 'a blank line goes between these two steps (--fix adds it)' })
    }
  }

  report({ failures }, args)
}

function main() {
  const argv = process.argv.slice(2)

  if (argv[0] === '--fix') fix(argv.slice(1))
  else judge(parseArgs(argv))
}

// The tests import the two functions above without running the command.
if (import.meta.url === pathToFileURL(process.argv[1]).href) main()
