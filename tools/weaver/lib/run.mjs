/**
 * Runs a command of a check in a folder and gives back how it ended with what it printed, output and errors in the
 * order they came. A command given as a path, such as `node_modules/.bin/eslint`, is taken from that folder. One that
 * cannot start leaves the check without a verdict: the check ends there, as a failure.
 */
import { spawn } from 'node:child_process'
import { resolve as resolvePath } from 'node:path'

const OUTPUT_LIMIT = 2 * 1024 * 1024

export function run(unit, cwd, command, args) {
  return new Promise((resolve) => {
    const chunks = []
    let size = 0
    const collect = (chunk) => {
      if (size < OUTPUT_LIMIT) chunks.push(chunk.subarray(0, OUTPUT_LIMIT - size))
      size += chunk.length
    }
    // The command stays in the process group of the check, which Weaver stops as a whole when the check is out of time.
    // Its output is compared and searched line by line: colour codes would hide what the lines say.
    const child = spawn(command.includes('/') ? resolvePath(cwd, command) : command, args, {
      cwd,
      env: { ...unit.env, FORCE_COLOR: '0', NO_COLOR: '1' },
      stdio: ['ignore', 'pipe', 'pipe'],
    })

    child.stdout.on('data', collect)
    child.stderr.on('data', collect)
    child.on('error', (error) => {
      console.error(`${command} did not start in ${cwd}: ${error.message}`)
      process.exit(2)
    })
    child.on('close', (code) => {
      const cut = size > OUTPUT_LIMIT ? `\n[output cut at ${String(OUTPUT_LIMIT)} bytes]` : ''

      resolve({ code: code ?? 1, output: Buffer.concat(chunks).toString('utf8') + cut })
    })
  })
}
