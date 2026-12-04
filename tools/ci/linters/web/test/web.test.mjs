import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { cpSync, existsSync, mkdirSync, mkdtempSync, rmSync, symlinkSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'

const HERE = dirname(fileURLToPath(import.meta.url))
const WEB = join(HERE, '../../../../../apps/web')
const MODULES = join(WEB, 'node_modules')
const IDENTITY = ['-c', 'user.name=test', '-c', 'user.email=test@example.invalid', '-c', 'commit.gpgsign=false']
// The checks that parse sources take ast-grep and TypeScript from the web client, there once it is installed.
const WITHOUT_AST_GREP = existsSync(join(MODULES, '.bin/ast-grep')) ? false : 'the web client dependencies are not installed'
const WITHOUT_TYPESCRIPT = existsSync(join(MODULES, 'typescript')) ? false : 'the web client dependencies are not installed'

function write(top, files) {
  for (const [path, text] of Object.entries(files)) {
    if (text === null) rmSync(join(top, path), { force: true })
    else {
      mkdirSync(dirname(join(top, path)), { recursive: true })
      writeFileSync(join(top, path), text)
    }
  }
}

/** Runs a check on a web client whose base is committed and whose head is the working tree. */
function check(script, base, head, { rules = false } = {}) {
  const top = mkdtempSync(join(tmpdir(), 'web-check-'))
  const git = (args) => execFileSync('git', ['-C', top, ...IDENTITY, ...args], { encoding: 'utf8' })

  try {
    git(['init', '-q'])
    writeFileSync(join(top, '.gitignore'), 'node_modules\n')
    if (existsSync(MODULES)) symlinkSync(MODULES, join(top, 'node_modules'))
    if (rules) cpSync(join(WEB, 'ast-grep'), join(top, 'ast-grep'), { recursive: true })
    write(top, base)
    git(['add', '-A'])
    git(['commit', '-q', '--allow-empty', '-m', 'base'])
    write(top, head)
    git(['add', '-A'])

    const run = (() => {
      try {
        return { code: 0, stdout: execFileSync(process.execPath, [join(HERE, '..', script), '--base', 'HEAD', '--json'], { cwd: top, encoding: 'utf8' }) }
      } catch (error) {
        return { code: error.status, stdout: error.stdout }
      }
    })()
    const result = JSON.parse(run.stdout.trim().split('\n').at(-1))
    const places = (list) => list.map(({ rule, file, line }) => `${rule} ${file}${line === undefined ? '' : `:${String(line)}`}`).sort()

    return { code: run.code, failures: places(result.failures), review: places(result.review), result }
  } finally {
    rmSync(top, { recursive: true, force: true })
  }
}

describe('check-naming', () => {
  test('refuses a file name that is not kebab-case and a kind folder file off its suffix', () => {
    const run = check('check-naming.mjs', {}, {
      'src/components/navbar/ui/NavBar.tsx': 'export {}\n',
      'src/features/catalog/explorer/lib/filters.ts': 'export {}\n',
      'src/features/catalog/explorer/hooks/use-explorer.queries.ts': 'export {}\n',
    })

    assert.equal(run.code, 1)
    assert.deepEqual(run.failures, ['N1 src/components/navbar/ui/NavBar.tsx', 'N2 src/features/catalog/explorer/lib/filters.ts'])
  })

  test('holds a unit test to the source it mirrors, a gate test apart', () => {
    const run = check('check-naming.mjs', { 'src/lib/dates/relative.helpers.ts': 'export {}\n' }, {
      '__tests__/unit/lib/dates/relative.helpers.test.ts': "it('x', () => {})\n",
      '__tests__/unit/lib/dates/relative.helpers.paris.test.ts': "it('x', () => {})\n",
      '__tests__/unit/routes.gate.test.ts': "it('x', () => {})\n",
      '__tests__/unit/lib/dates/absent.test.ts': "it('x', () => {})\n",
    })

    assert.deepEqual(run.failures, ['Q1 __tests__/unit/lib/dates/absent.test.ts'])
  })
})

describe('check-folders', () => {
  test('refuses a layer outside the list, a page that is no route module and a bucket folder', () => {
    const run = check('check-folders.mjs', { 'src/main.tsx': 'export {}\n' }, {
      'src/services/http.ts': 'export {}\n',
      'src/pages/catalog/explorer.tsx': 'export {}\n',
      'src/lib/utils/strings.ts': 'export {}\n',
      'src/App.tsx': 'export {}\n',
    })

    assert.deepEqual(run.failures, [
      'A11 src/App.tsx',
      'A11 src/services/http.ts',
      'A12 src/pages/catalog/explorer.tsx',
      'N7 src/lib/utils/strings.ts',
    ])
  })

  test('counts six source files a folder, the shadcn primitives apart', () => {
    const files = (folder) => Object.fromEntries([1, 2, 3, 4, 5, 6, 7].map((index) => [`${folder}/file-${String(index)}.tsx`, 'export {}\n']))
    const run = check('check-folders.mjs', {}, { ...files('src/components/primitives'), ...files('src/components/shelf/ui') })

    assert.deepEqual(
      run.failures.filter((failure) => failure.startsWith('A14')),
      [1, 2, 3, 4, 5, 6, 7].map((index) => `A14 src/components/shelf/ui/file-${String(index)}.tsx`),
    )
  })

  test('puts every file of a feature in a kind folder, and one index.ts at its root only', () => {
    const run = check('check-folders.mjs', {}, {
      'src/features/catalog/explorer/index.ts': 'export {}\n',
      'src/features/catalog/explorer/ui/explorer.tsx': 'export {}\n',
      'src/features/catalog/explorer/ui/index.ts': 'export {}\n',
      'src/features/catalog/genres/genre-bar.tsx': 'export {}\n',
    })

    assert.deepEqual(run.failures, ['A17 src/features/catalog/genres/genre-bar.tsx', 'A4 src/features/catalog/explorer/ui/index.ts'])
  })
})

describe('check-comments', { skip: WITHOUT_AST_GREP }, () => {
  test('refuses a banner and lists every other new comment for review, tool directives apart', () => {
    const run = check('check-comments.mjs', { 'src/lib/a.ts': 'export const a = 1\n' }, {
      'src/lib/a.ts': [
        '// ---------- Helpers ----------',
        'export const a = 1',
        '// The API counts chapters from one.',
        'export const b = 2',
        '// eslint-disable-next-line no-console -- the one diagnostic',
        'export const c = 3',
        '',
      ].join('\n'),
    })

    assert.equal(run.code, 1)
    assert.deepEqual(run.failures, ['C4 src/lib/a.ts:1'])
    assert.deepEqual(run.review, ['C1 src/lib/a.ts:3'])
  })
})

describe('check-english', { skip: WITHOUT_AST_GREP }, () => {
  test('refuses French in a new comment or test name, never in product copy', () => {
    const run = check('check-english.mjs', {}, {
      'src/features/catalog/explorer/ui/empty.tsx': [
        '// Affiche le message quand la recherche est vide.',
        "export const Empty = () => <p>Aucun résultat pour cette recherche</p>",
        "export const label = 'Ajouter à la bibliothèque'",
        '// Shown when the search finds nothing: `Aucun résultat`.',
        '',
      ].join('\n'),
      '__tests__/unit/features/catalog/explorer/ui/empty.test.tsx': [
        "describe('Empty', () => {",
        "  it('affiche le message pour la recherche vide', () => {})",
        "  it('shows the message', () => {})",
        '})',
        '',
      ].join('\n'),
    })

    assert.equal(run.code, 1)
    assert.deepEqual(run.failures, ['L1 __tests__/unit/features/catalog/explorer/ui/empty.test.tsx:2', 'L1 src/features/catalog/explorer/ui/empty.tsx:1'])
  })

  test('leaves the French a change did not touch', () => {
    const base = { 'src/lib/a.ts': '// Les chapitres sont comptés depuis un.\nexport const a = 1\n' }
    const run = check('check-english.mjs', base, { 'src/lib/a.ts': '// Les chapitres sont comptés depuis un.\nexport const a = 2\n' })

    assert.equal(run.code, 0)
  })
})

describe('check-assertions', { skip: WITHOUT_AST_GREP }, () => {
  test('lists a new type assertion for review, `as const` apart, and marks a double one', () => {
    const run = check('check-assertions.mjs', {}, {
      'src/lib/a.ts': ["export const a = JSON.parse('1') as number", 'export const b = [1] as const', 'export const c = x as unknown as string', ''].join('\n'),
    })

    assert.equal(run.code, 0)
    assert.deepEqual(run.review, ['T6 src/lib/a.ts:1', 'T6 src/lib/a.ts:3'])
    assert.match(run.result.review[1].message, /^double assertion/)
  })
})

describe('check-test-counts', { skip: WITHOUT_TYPESCRIPT }, () => {
  const tests = (count) => Array.from({ length: count }, (_, index) => `it('case ${String(index)}', () => { expect(${String(index)}).toBe(${String(index)}) })`).join('\n')

  test('refuses a test file that loses cases, and lists a deleted one', () => {
    const base = { '__tests__/unit/a.test.ts': tests(3), '__tests__/unit/b.test.ts': tests(1) }
    const run = check('check-test-counts.mjs', base, { '__tests__/unit/a.test.ts': tests(2), '__tests__/unit/b.test.ts': null })

    assert.equal(run.code, 1)
    assert.deepEqual(run.failures, ['H8 __tests__/unit/a.test.ts'])
    assert.deepEqual(run.review, ['H9 __tests__/unit/b.test.ts'])
  })

  test('lists tests that moved to another file of the change for review', () => {
    const base = { '__tests__/unit/a.test.ts': tests(3) }
    const run = check('check-test-counts.mjs', base, { '__tests__/unit/a.test.ts': tests(1), '__tests__/unit/c.test.ts': tests(2) })

    assert.equal(run.code, 0)
    assert.deepEqual(run.review, ['H8 __tests__/unit/a.test.ts'])
  })
})

describe('check-ast-grep', { skip: WITHOUT_AST_GREP }, () => {
  test('fails for a violation a change adds, not for one the file already had', () => {
    const base = { 'src/lib/a.ts': "export const style = { color: '#fff' }\n" }
    const head = {
      'src/lib/a.ts': "export const style = { color: '#fff' }\nexport const other = { color: '#000' }\n",
      'src/lib/b.ts': "export const style = { color: '#fff' }\n",
    }
    const run = check('check-ast-grep.mjs', base, head, { rules: true })

    assert.equal(run.code, 1)
    assert.deepEqual(run.failures, ['no-raw-color src/lib/a.ts:2', 'no-raw-color src/lib/b.ts:1'])
  })
})
