#!/usr/bin/env node
/**
 * Tells an agent, right after a tool call, what ESLint reports of the files the call changed and that the call added:
 *
 *   node ../../tools/weaver/warnings/web-lint.mjs {files}
 *
 * It runs in apps/web, on the files Weaver names. Two kinds of problems are left out. What `eslint --fix` repairs: the
 * repair of the check handles it when the task ends. And what the file already held before the call: a file with a
 * problem is linted a second time, as it was before, and only what is new is told.
 *
 * The verdict is the exit status: 1 when the call added a problem, with one line for each. A lint that cannot run says
 * nothing: the end of the task still judges.
 */
import { spawn } from 'node:child_process'
import { relative, resolve } from 'node:path'
import { contentOf, toolCall } from '../lib/call.mjs'
import { newProblems } from '../lib/new-problems.mjs'

const ESLINT = 'node_modules/.bin/eslint'
// A call that changes more files than this is a batch: its first files are enough to say that something is wrong.
const MAX_FILES = 5

// ESLint lints the text given on its standard input as the file of that name. Its TypeScript parser reads the file
// from the disk instead when it believes nothing changes during a run: it is told otherwise.
function lint(file, text) {
  return new Promise((done) => {
    const child = spawn(resolve(ESLINT), ['--stdin', '--stdin-filename', file, '--format', 'json'], {
      env: { ...process.env, TSESTREE_SINGLE_RUN: 'false' },
      stdio: ['pipe', 'pipe', 'ignore'],
    })
    const chunks = []

    child.stdout.on('data', (chunk) => chunks.push(chunk))
    child.on('error', () => done(null))
    child.on('close', () => done(problemsOf(Buffer.concat(chunks).toString('utf8'))))
    // ESLint may end before it has read everything it is given.
    child.stdin.on('error', () => {})
    child.stdin.end(text)
  })
}

// The problems of the one file linted, apart from those `--fix` repairs; null when ESLint printed no report.
function problemsOf(output) {
  try {
    const [result] = JSON.parse(output)

    return result.messages
      .filter((message) => message.fix === undefined)
      .map((message) => ({
        rule: message.ruleId ?? 'error',
        message: message.message,
        line: message.line ?? 0,
        column: message.column ?? 0,
      }))
  } catch {
    return null
  }
}

async function added(call, file) {
  const path = relative(call.top, resolve(file))
  const { before = null, after = null } = call.files.find((changed) => changed.path === path) ?? {}
  const now = after === null ? null : await lint(file, contentOf(call, after))

  if (now === null || now.length === 0) return []

  const earlier = before === null ? [] : await lint(file, contentOf(call, before))

  // A file that could not be linted as it was is told whole: better said twice than not at all.
  return newProblems(earlier ?? [], now).map((problem) => ({ ...problem, path }))
}

const call = toolCall()
const problems = (await Promise.all(process.argv.slice(2, 2 + MAX_FILES).map((file) => added(call, file)))).flat()

for (const { path, line, column, rule, message } of problems) console.log(`${path}:${String(line)}:${String(column)}  ${rule}  ${message}`)

process.exitCode = problems.length > 0 ? 1 : 0
