/**
 * The web client of a fixture, for the checks that run in it: stand-ins for its tools, and a run of a check that gives its
 * verdict by its exit status.
 */
import { spawnSync } from 'node:child_process'
import { mkdirSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'

export const WEB = 'apps/web'

/** The folder of the unit, where a check keeps what it or another check reads later. */
export const unitDir = (fixture) => dirname(fixture.env.WEAVER_UNIT_DIFF)

/**
 * Puts each tool, a script for node, where the checks look for it: in `node_modules/.bin` of the web client. Called once
 * the fixture is made, the tools are in neither tree of the unit, as in a repository that ignores `node_modules`.
 */
export function installTools(fixture, tools) {
  const bin = join(fixture.top, WEB, 'node_modules/.bin')

  mkdirSync(bin, { recursive: true })
  for (const [name, source] of Object.entries(tools)) writeFileSync(join(bin, name), `#!/usr/bin/env node\n${source}`, { mode: 0o755 })
}

export function runInWeb(fixture, script, args = []) {
  const result = spawnSync(process.execPath, [script, ...args], { cwd: join(fixture.top, WEB), encoding: 'utf8', env: fixture.env })

  return { code: result.status, output: `${result.stdout}${result.stderr}` }
}
