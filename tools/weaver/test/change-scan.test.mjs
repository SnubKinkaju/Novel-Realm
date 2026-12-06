import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { globToRegExp } from '../lib/glob.mjs'
import { runCheck, unitFixture } from './fixtures.mjs'

const CHANGE_SCAN = fileURLToPath(new URL('../checks/change-scan.mjs', import.meta.url))
const GUARDS = '.weaver/project/guards.json'

function scan(base, head) {
  const fixture = unitFixture(base, head)

  try {
    return runCheck(fixture, CHANGE_SCAN)
  } finally {
    fixture.remove()
  }
}

const guards = (declared) => ({ [GUARDS]: JSON.stringify(declared) })
const places = (run) => run.findings.map(({ rule, file, line }) => `${rule} ${file}${line === undefined ? '' : `:${String(line)}`}`).sort()
const under = (run, rule) => run.findings.filter((finding) => finding.rule === rule)
const filesUnder = (run, rule) =>
  under(run, rule)
    .map((finding) => finding.file)
    .sort()

describe('globs', () => {
  const matches = (glob, path) => globToRegExp(glob).test(path)

  test('`*` stays within a folder, `**/` crosses any number of them, none included, and `**` is anything', () => {
    assert.equal(matches('src/*.ts', 'src/a.ts'), true)
    assert.equal(matches('src/*.ts', 'src/deep/a.ts'), false)
    assert.equal(matches('src/**/*.ts', 'src/a.ts'), true)
    assert.equal(matches('src/**/*.ts', 'src/deep/er/a.ts'), true)
    assert.equal(matches('**/*.sql', 'query.sql'), true)
    assert.equal(matches('src/**', 'src/deep/a.css'), true)
    assert.equal(matches('src/**', 'src'), false)
    assert.equal(matches('client/tsconfig*.json', 'client/tsconfig.json'), true)
  })

  test('`?` is one character that is not a slash', () => {
    assert.equal(matches('a?b.txt', 'axb.txt'), true)
    assert.equal(matches('a?b.txt', 'ab.txt'), false)
    assert.equal(matches('a?b.txt', 'axxb.txt'), false)
    assert.equal(matches('a?b.txt', 'a/b.txt'), false)
  })

  test('a glob matches the whole path, and its other characters stand for themselves', () => {
    assert.equal(matches('src/a.ts', 'src/axts'), false)
    assert.equal(matches('src', 'src/a.ts'), false)
    assert.equal(matches('a.ts', 'src/a.ts'), false)
    assert.equal(matches('docs/(draft)/[a]+{b}.md', 'docs/(draft)/[a]+{b}.md'), true)
    assert.equal(matches('docs/[ab].md', 'docs/a.md'), false)
  })
})

describe('change-scan, on the lines the unit added', () => {
  test('lists a suppression, and refuses @ts-ignore and the exclusion comments, where a directive opens its comment', () => {
    const run = scan(
      {},
      {
        'src/a.tsx': [
          '// eslint-disable-next-line no-console -- demo',
          'console.log(1)',
          '// @ts-expect-error the type refuses it',
          'const a = 1 /* ast-grep-ignore */',
          '// @ts-ignore',
          '/** @ts-nocheck */',
          '/* v8 ignore next */',
          '// c8 ignore start',
          '/* istanbul ignore next */',
          '// jscpd:ignore-start',
          '// jscpd:ignore-end',
          '  // prettier-ignore',
          '{/* eslint-disable-next-line */}',
          '// A comment that mentions @ts-expect-error or prettier-ignore is prose.',
          "const text = '@ts-ignore'",
          '// @ts-ignored is another word',
          '',
        ].join('\n'),
      },
    )

    assert.equal(run.code, 0)
    assert.deepEqual(places(run), [
      'no-exclusion-comments src/a.tsx:10',
      'no-exclusion-comments src/a.tsx:11',
      'no-exclusion-comments src/a.tsx:12',
      'no-exclusion-comments src/a.tsx:7',
      'no-exclusion-comments src/a.tsx:8',
      'no-exclusion-comments src/a.tsx:9',
      'no-ts-ignore src/a.tsx:5',
      'no-ts-ignore src/a.tsx:6',
      'suppressions-flagged src/a.tsx:1',
      'suppressions-flagged src/a.tsx:13',
      'suppressions-flagged src/a.tsx:3',
      'suppressions-flagged src/a.tsx:4',
    ])
    assert.equal(under(run, 'no-ts-ignore')[0].message, '@ts-ignore and @ts-nocheck are refused: // @ts-ignore')
    assert.equal(
      under(run, 'no-exclusion-comments').at(-1).message,
      'coverage, duplication and formatting exclusions are refused: // prettier-ignore',
    )
    assert.equal(under(run, 'suppressions-flagged')[0].message, 'new suppression: // eslint-disable-next-line no-console -- demo')
  })

  test('lists a suppression in Kotlin and Java, annotation or comment, and not a mention of one', () => {
    const run = scan(
      {},
      {
        'apps/mobile/app/src/main/java/A.kt': [
          '@Suppress("LongMethod")',
          '@file:Suppress("TooManyFunctions")',
          'fun a() = Unit // ktlint-disable max-line-length',
          '//noinspection UnusedSymbol',
          '@SuppressLint("NewApi")',
          'val text = "@Suppress(nothing)"',
          '// Writing @Suppress in prose is not one.',
          '',
        ].join('\n'),
        'apps/api/src/main/java/B.java': '@SuppressWarnings("unchecked")\nclass B {}\n',
        'apps/mobile/app/build.gradle.kts': '@Suppress("UnstableApiUsage")\n',
      },
    )

    assert.deepEqual(places(run).filter((place) => place.startsWith('suppressions-flagged')), [
      'suppressions-flagged apps/api/src/main/java/B.java:1',
      'suppressions-flagged apps/mobile/app/build.gradle.kts:1',
      'suppressions-flagged apps/mobile/app/src/main/java/A.kt:1',
      'suppressions-flagged apps/mobile/app/src/main/java/A.kt:2',
      'suppressions-flagged apps/mobile/app/src/main/java/A.kt:3',
      'suppressions-flagged apps/mobile/app/src/main/java/A.kt:4',
      'suppressions-flagged apps/mobile/app/src/main/java/A.kt:5',
    ])
  })

  test('leaves alone the lines that were there before the unit', () => {
    const run = scan(
      { 'src/a.ts': '// @ts-ignore\nexport const a = 1\nexport const b = 2\n// eslint-disable-next-line\nexport const c = 3\n' },
      {
        'src/a.ts':
          '// @ts-ignore\nexport const a = 1\nexport const b = 2 // prettier-ignore\n// eslint-disable-next-line\nexport const c = 3\n// @ts-nocheck\n',
      },
    )

    assert.deepEqual(places(run), ['no-exclusion-comments src/a.ts:3', 'no-ts-ignore src/a.ts:6'])
  })

  test('reads code files only, under the path the unit leaves them at', () => {
    const directive = '// @ts-ignore\n'
    const moved = `export const moved = 1\nexport const kept = 2\nexport const last = 3\n`
    const run = scan(
      { 'src/old-name.ts': moved, 'src/gone.ts': 'export const gone = 1\n' },
      {
        'src/a.ts': directive,
        'src/b.js': directive,
        'src/c.jsx': directive,
        'src/d.mjs': directive,
        'src/e.cjs': directive,
        'src/f.css': '/* prettier-ignore */\n',
        'docs/guide.md': directive,
        'api/a.py': directive,
        'apps/mobile/A.kt': '// a Kotlin comment\n',
        'config.json': directive,
        'src/a.ts.txt': directive,
        'src/old-name.ts': null,
        'src/new-name.ts': `${moved}${directive}`,
        'src/gone.ts': null,
      },
    )

    assert.deepEqual(places(run), [
      'no-exclusion-comments src/f.css:1',
      'no-ts-ignore src/a.ts:1',
      'no-ts-ignore src/b.js:1',
      'no-ts-ignore src/c.jsx:1',
      'no-ts-ignore src/d.mjs:1',
      'no-ts-ignore src/e.cjs:1',
      'no-ts-ignore src/new-name.ts:4',
    ])
  })

  test('refuses a card number added to a Markdown file or under docs/, and leaves code and older lines alone', () => {
    const run = scan(
      { 'docs/lot.json': '{ "purpose": "Card 63: kept from before" }\n' },
      {
        'docs/lot.json': '{ "purpose": "Card 63: kept from before" }\n{ "limits": "the fixes of cards 286 to 289" }\n',
        'docs/guide.md': [
          '- Card: #48',
          'See Weaver card 198 and card #27.',
          'Issue #701 and the card layout stay prose.',
          '`--card: 0 0% 100%` on `--card #18181b` is a color.',
          'Scorecards 3 and the cardinality 2 are other words.',
          '',
        ].join('\n'),
        'README.md': 'Cards 4, 155 and 70.\n',
        'src/a.ts': '// card 12\n',
      },
    )

    assert.equal(run.code, 0)
    assert.deepEqual(places(run), [
      'no-card-numbers README.md:1',
      'no-card-numbers docs/guide.md:1',
      'no-card-numbers docs/guide.md:2',
      'no-card-numbers docs/lot.json:2',
    ])
    assert.match(under(run, 'no-card-numbers')[0].message, /say what the card says: Cards 4, 155 and 70\.$/)
  })

  test('finds nothing in a change that holds none of it', () => {
    const run = scan({ 'src/a.ts': 'export const a = 1\n' }, { 'src/a.ts': 'export const a = 2\n', 'README.md': '# Project\n' })

    assert.equal(run.code, 0)
    assert.deepEqual(run.findings, [])
  })
})

describe('change-scan, on the files the unit changed', () => {
  test("flags a change to the agents' instructions, and a new guide as a new guide", () => {
    const run = scan(
      {
        'AGENTS.md': '# Agents\n',
        'CLAUDE.md': '# Claude\n',
        '.agents/skills/review.md': '# Review\n',
        '.agents/old.md': '# Old\n',
        'docs/contributing/testing.md': '# Testing\n',
        'apps/mobile/AGENTS.md': '# Client\n',
        'docs/AGENTS.md.md': '# Not instructions\n',
        'README.md': '# Project\n',
      },
      {
        'AGENTS.md': '# Agents\n\nMore.\n',
        'CLAUDE.md': '# Claude\n\nMore.\n',
        '.agents/skills/review.md': '# Review\n\nMore.\n',
        '.agents/old.md': null,
        'docs/contributing/testing.md': '# Testing\n\nMore.\n',
        'apps/mobile/AGENTS.md': '# Client\n\nMore.\n',
        'docs/AGENTS.md.md': '# Not instructions\n\nMore.\n',
        'README.md': '# Project\n\nMore.\n',
        'apps/api/AGENTS.md': '# A new one\n',
        'docs/contributing/new-guide.md': '# New\n',
      },
    )

    assert.deepEqual(filesUnder(run, 'agent-instructions-flagged'), [
      '.agents/old.md',
      '.agents/skills/review.md',
      'AGENTS.md',
      'CLAUDE.md',
      'apps/mobile/AGENTS.md',
      'docs/contributing/testing.md',
    ])
    assert.deepEqual(under(run, 'new-contributing-guide-flagged'), [
      {
        rule: 'new-contributing-guide-flagged',
        file: 'docs/contributing/new-guide.md',
        message: 'a file was created under docs/contributing/',
      },
    ])
    assert.equal(run.findings.length, 7)
  })

  test('flags the dependency fields and the scripts of a package.json, each for what changed', () => {
    const before = {
      name: 'client',
      version: '1.0.0',
      scripts: { lint: 'eslint src' },
      dependencies: { react: '19' },
      devDependencies: { eslint: '9' },
    }
    const text = (content) => `${JSON.stringify(content, null, 2)}\n`
    const run = scan(
      {
        'apps/web/package.json': text(before),
        'tools/a/package.json': text(before),
        'tools/moved/package.json': text({ ...before, name: 'moved' }),
        'tools/gone/package.json': text({ name: 'gone', scripts: { build: 'tsc' }, peerDependencies: { react: '19' } }),
      },
      {
        'apps/web/package.json': text({
          ...before,
          scripts: { lint: 'eslint .' },
          devDependencies: { eslint: '9', 'left-pad': '1' },
          engines: { node: '24' },
        }),
        'tools/a/package.json': text({ ...before, version: '1.0.1' }),
        'tools/moved/package.json': null,
        'tools/elsewhere/package.json': text({ ...before, name: 'moved' }),
        'tools/gone/package.json': null,
        'tools/new/package.json': text({
          name: 'new',
          scripts: { test: 'node --test' },
          optionalDependencies: { fsevents: '2' },
          overrides: { a: '1' },
        }),
      },
    )
    const said = (rule) => under(run, rule).map((finding) => `${finding.file}: ${finding.message}`)

    assert.deepEqual(said('dependency-changes-flagged'), [
      'apps/web/package.json: devDependencies changed',
      'apps/web/package.json: engines changed',
      'tools/gone/package.json: peerDependencies changed',
      'tools/new/package.json: optionalDependencies changed',
      'tools/new/package.json: overrides changed',
    ])
    assert.deepEqual(said('package-scripts-flagged'), [
      'apps/web/package.json: the scripts field changed',
      'tools/gone/package.json: the scripts field changed',
      'tools/new/package.json: the scripts field changed',
    ])
    assert.equal(run.findings.length, 8)
  })

  test('flags a Gradle build file, the version catalog, the wrapper and a lockfile, and no other file of the build', () => {
    const run = scan(
      {},
      {
        'apps/mobile/app/build.gradle.kts': 'plugins {}\n',
        'apps/mobile/build.gradle.kts': 'plugins {}\n',
        'apps/mobile/settings.gradle.kts': 'rootProject.name = "m"\n',
        'apps/api/build.gradle': 'plugins {}\n',
        'apps/api/settings.gradle': "rootProject.name = 'api'\n",
        'apps/mobile/gradle/libs.versions.toml': '[versions]\n',
        'apps/mobile/gradle/wrapper/gradle-wrapper.properties': 'distributionUrl=x\n',
        'apps/web/package-lock.json': '{}\n',
        'apps/mobile/gradle.lockfile': 'empty=\n',
        'apps/mobile/gradle.properties': 'org.gradle.jvmargs=-Xmx2g\n',
        'apps/mobile/app/proguard-rules.pro': '-keep class a\n',
        'docs/my-build.gradle.md': '# not a build\n',
      },
    )

    assert.deepEqual(run.findings.map((finding) => `${finding.rule} ${finding.file}: ${finding.message}`).sort(), [
      'dependency-changes-flagged apps/api/build.gradle: a Gradle build file changed; the owner approves its plugins and dependencies',
      'dependency-changes-flagged apps/api/settings.gradle: a Gradle build file changed; the owner approves its plugins and dependencies',
      'dependency-changes-flagged apps/mobile/app/build.gradle.kts: a Gradle build file changed; the owner approves its plugins and dependencies',
      'dependency-changes-flagged apps/mobile/build.gradle.kts: a Gradle build file changed; the owner approves its plugins and dependencies',
      'dependency-changes-flagged apps/mobile/gradle.lockfile: the lockfile changed',
      'dependency-changes-flagged apps/mobile/gradle/libs.versions.toml: the version catalog changed; the owner approves the exact libraries and versions',
      'dependency-changes-flagged apps/mobile/gradle/wrapper/gradle-wrapper.properties: the Gradle wrapper changed; the owner approves the Gradle version',
      'dependency-changes-flagged apps/mobile/settings.gradle.kts: a Gradle build file changed; the owner approves its plugins and dependencies',
      'dependency-changes-flagged apps/web/package-lock.json: the lockfile changed',
    ])
  })

  test('fails without a verdict on a package.json it cannot read', () => {
    const run = scan({ 'package.json': '{"scripts":{}}\n' }, { 'package.json': '{"scripts":\n' })

    assert.equal(run.code, 1)
    assert.equal(run.findings, null)
    assert.match(run.stdout, /package\.json is not JSON after the unit/)
  })
})

describe('change-scan, on the files the guards protect', () => {
  const declared = {
    $schema: './guards.schema.json',
    'git-writes': { statement: 'Agents never write to git.', runs: ['git commit'], writes: ['.git/**'] },
    'broad-kills': { statement: 'No broad kill.', runs: ['killall'] },
    'protected-files': {
      statement: 'The checks are the owner’s.',
      writes: [
        'tools/ci/**',
        'apps/web/tsconfig*.json',
        '**/*.test-vectors.json',
        'apps/api/**/fixtures/**',
        'a?b.txt',
        '.gitattributes',
      ],
    },
    'commit-checks': { statement: 'The commit checks are the owner’s.', writes: ['tools/ci/commits/**'] },
  }
  const change = {
    'tools/ci/commits/hook.sh': '#!/bin/sh\n',
    'tools/ci/linters/deep/er/rule.py': 'RULE = 1\n',
    'tools/ci.md': '# Not under tools/ci\n',
    'apps/web/tsconfig.json': '{}\n',
    'apps/web/tsconfig.app.json': '{}\n',
    'apps/web/src/tsconfig.app.json': '{}\n',
    'edge.test-vectors.json': '[]\n',
    'scripts/deep/tag.test-vectors.json': '[]\n',
    'apps/api/fixtures/a.json': '{}\n',
    'apps/api/tests/db/fixtures/deep/b.json': '{}\n',
    'apps/api/fixtures.json': '{}\n',
    'axb.txt': 'x\n',
    'ab.txt': 'none\n',
    'a/b.txt': 'slash\n',
    '.gitattributes': '* text=auto\n',
    'docs/.gitattributes': '* text=auto\n',
    xgitattributes: 'not the file\n',
    'src/a.ts': 'export const a = 1\n',
  }

  test('flags a changed file that a `writes` glob of a guard matches, and names the guard', () => {
    const run = scan(guards(declared), change)

    assert.equal(run.code, 0)
    assert.deepEqual(run.findings.map((finding) => `${finding.file}: ${finding.message}`).sort(), [
      '.gitattributes: the guard protected-files keeps agents from writing .gitattributes',
      'apps/api/fixtures/a.json: the guard protected-files keeps agents from writing apps/api/**/fixtures/**',
      'apps/api/tests/db/fixtures/deep/b.json: the guard protected-files keeps agents from writing apps/api/**/fixtures/**',
      'apps/web/tsconfig.app.json: the guard protected-files keeps agents from writing apps/web/tsconfig*.json',
      'apps/web/tsconfig.json: the guard protected-files keeps agents from writing apps/web/tsconfig*.json',
      'axb.txt: the guard protected-files keeps agents from writing a?b.txt',
      'edge.test-vectors.json: the guard protected-files keeps agents from writing **/*.test-vectors.json',
      'scripts/deep/tag.test-vectors.json: the guard protected-files keeps agents from writing **/*.test-vectors.json',
      'tools/ci/commits/hook.sh: the guard commit-checks keeps agents from writing tools/ci/commits/**',
      'tools/ci/commits/hook.sh: the guard protected-files keeps agents from writing tools/ci/**',
      'tools/ci/linters/deep/er/rule.py: the guard protected-files keeps agents from writing tools/ci/**',
    ])
    assert.ok(run.findings.every((finding) => finding.rule === 'protected-files-flagged'))
  })

  test('reports nothing under this rule while the project declares no guard', () => {
    const run = scan({}, change)

    assert.equal(run.code, 0)
    assert.deepEqual(run.findings, [])
  })

  test('flags a protected file that the unit removed or moved away', () => {
    const script = '#!/bin/sh\necho checked\nexit 0\n'
    const run = scan(
      { ...guards(declared), 'tools/ci/check.sh': script, 'tools/ci/old.sh': '#!/bin/sh\n' },
      { 'tools/ci/check.sh': null, 'scripts/check.sh': script, 'tools/ci/old.sh': null },
    )

    assert.deepEqual(places(run), ['protected-files-flagged scripts/check.sh', 'protected-files-flagged tools/ci/old.sh'])
  })

  test('does not judge the lines of a protected file, which it reports as changed', () => {
    const files = { 'tools/ci/check.mjs': '// @ts-ignore\n', 'src/a.ts': '// @ts-ignore\n' }

    assert.deepEqual(places(scan(guards(declared), files)), ['no-ts-ignore src/a.ts:1', 'protected-files-flagged tools/ci/check.mjs'])
    assert.deepEqual(places(scan({}, files)), ['no-ts-ignore src/a.ts:1', 'no-ts-ignore tools/ci/check.mjs:1'])
  })

  test('fails without a verdict on guards it cannot read', () => {
    const unreadable = scan({ [GUARDS]: '{"protected-files":' }, change)
    const misdeclared = scan(guards({ 'protected-files': { statement: 'One glob, not a list.', writes: 'tools/ci/**' } }), change)

    for (const run of [unreadable, misdeclared]) {
      assert.equal(run.code, 1)
      assert.equal(run.findings, null)
      assert.match(run.stdout, /\.weaver\/project\/guards\.json could not be read/)
    }
  })
})

describe('change-scan, on the database schema', () => {
  const applied = '2026-08-09_reaction_emojis.sql'
  const base = {
    [`db/migrations/${applied}`]: 'ALTER TABLE a ADD COLUMN IF NOT EXISTS b int;\n',
    'db/init/01_init.sql': 'CREATE TABLE IF NOT EXISTS a (id int);\n',
    'db/schema_snapshot.sql': 'SELECT 1;\n',
  }

  test('lists a new migration and the schema files brought in line, and refuses nothing', () => {
    const run = scan(base, {
      'db/migrations/2026-12-05_shelf_order.sql': 'ALTER TABLE a ADD COLUMN IF NOT EXISTS c int;\n',
      'db/init/01_init.sql': 'CREATE TABLE IF NOT EXISTS a (id int, c int);\n',
      'db/schema_snapshot.sql': 'SELECT 2;\n',
    })

    assert.equal(run.code, 0)
    assert.deepEqual(places(run), [
      'schema-changes-flagged db/init/01_init.sql',
      'schema-changes-flagged db/migrations/2026-12-05_shelf_order.sql',
      'schema-changes-flagged db/schema_snapshot.sql',
    ])
  })

  test('refuses an applied migration edited, removed or moved, under the path it had before the unit', () => {
    const edited = scan(base, { [`db/migrations/${applied}`]: 'ALTER TABLE a ADD COLUMN IF NOT EXISTS z int;\n' })
    const removed = scan(base, { [`db/migrations/${applied}`]: null })
    const moved = scan(base, { [`db/migrations/${applied}`]: null, 'db/old/reaction_emojis.sql': base[`db/migrations/${applied}`] })

    for (const run of [edited, removed, moved]) {
      assert.deepEqual(filesUnder(run, 'applied-migrations-frozen'), [`db/migrations/${applied}`])
    }
  })

  test('leaves alone a file of db/ outside the schema and a migration folder elsewhere', () => {
    const run = scan(base, { 'db/backups/README.md': '# Backups\n', 'apps/api/db/migrations/x.sql': 'SELECT 1;\n' })

    assert.deepEqual(under(run, 'schema-changes-flagged'), [])
    assert.deepEqual(under(run, 'applied-migrations-frozen'), [])
  })
})
