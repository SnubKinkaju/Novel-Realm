import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { describe, test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { missingBlankLines, withBlankLines } from '../check-spacing.mjs'
import { scan } from '../lexer.mjs'

const HERE = dirname(fileURLToPath(import.meta.url))
const IDENTITY = ['-c', 'user.name=test', '-c', 'user.email=test@example.invalid', '-c', 'commit.gpgsign=false']
const MAIN = 'app/src/main/java/com/novelrealm/mobile'
const TEST = 'app/src/test/java/com/novelrealm/mobile'

function write(top, files) {
  for (const [path, text] of Object.entries(files)) {
    if (text === null) rmSync(join(top, path), { force: true })
    else {
      mkdirSync(dirname(join(top, path)), { recursive: true })
      writeFileSync(join(top, path), text)
    }
  }
}

/** Runs a check on a project whose base is committed and whose head is the working tree. */
function check(script, base, head, options = []) {
  const top = mkdtempSync(join(tmpdir(), 'jvm-check-'))
  const git = (args) => execFileSync('git', ['-C', top, ...IDENTITY, ...args], { encoding: 'utf8' })

  try {
    git(['init', '-q'])
    write(top, base)
    git(['add', '-A'])
    git(['commit', '-q', '--allow-empty', '-m', 'base'])
    write(top, head)
    git(['add', '-A'])

    const run = (() => {
      try {
        return { code: 0, stdout: execFileSync(process.execPath, [join(HERE, '..', script), ...options, '--base', 'HEAD', '--json'], { cwd: top, encoding: 'utf8' }) }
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

describe('lexer', () => {
  test('tells comments from strings, raw strings, templates and characters, and nested block comments', () => {
    const source = [
      'val a = "// not a comment" // one',
      'val b = """',
      '/* still a string */ ${"}" + x}',
      '"""',
      "val c = '/' /* two /* nested */ end */",
      'val d = "${map["k"]} // in a template"',
      '',
    ].join('\n')
    const { comments, code } = scan(source)

    assert.deepEqual(
      comments.map(({ text, start }) => [start, text]),
      [
        [1, '// one'],
        [5, '/* two /* nested */ end */'],
      ],
    )
    assert.equal(code.split('\n').length, source.split('\n').length)
    assert.doesNotMatch(code, /not a comment|still a string|two/)
  })

  test('ends a Java block comment at its first close, and reads no template in a Java string', () => {
    const source = '/* Match the /api/* routes. */\nclass A {}\nString s = "${"; // end\n'
    const { comments, code } = scan(source, 'src/main/java/A.java')

    assert.deepEqual(
      comments.map(({ text, start }) => [start, text]),
      [
        [1, '/* Match the /api/* routes. */'],
        [3, '// end'],
      ],
    )
    assert.match(code, /class A \{\}/)
  })
})

describe('check-comments', () => {
  test('lists each new comment for review, fails a decorative one, and leaves directives and older comments alone', () => {
    const run = check(
      'check-comments.mjs',
      { [`${MAIN}/A.kt`]: '// old comment\nval a = 1\n' },
      {
        [`${MAIN}/A.kt`]: [
          '// old comment',
          'val a = 1',
          '// The API sends the count as a string: parse it here.',
          '// ─── Helpers ───',
          '// Helpers',
          '//noinspection UnusedSymbol',
          'val s = "// not a comment"',
          '',
        ].join('\n'),
        'app/build.gradle.kts': '// ==== banner ====\n',
      },
    )

    assert.equal(run.code, 1)
    assert.deepEqual(run.failures, ['C4 app/build.gradle.kts:1', `C4 ${MAIN}/A.kt:4`, `C4 ${MAIN}/A.kt:5`])
    assert.deepEqual(run.review, [`C1 ${MAIN}/A.kt:3`])
  })
})

describe('check-naming', () => {
  test('asks for UpperCamelCase files in lowercase packages, the suffix of a role folder, and tests that mirror a source', () => {
    const run = check(
      'check-naming.mjs',
      { [`${MAIN}/data/repository/NovelRepository.kt`]: 'class NovelRepository\n' },
      {
        [`${MAIN}/data/repository/Novels.kt`]: 'class Novels\n',
        [`${MAIN}/data/remote/api/NovelApi.kt`]: 'interface NovelApi\n',
        [`${MAIN}/data/remote/dto/novelDto.kt`]: 'class NovelDto\n',
        [`${MAIN}/ui/readerScreen/Reader.kt`]: 'fun Reader() = Unit\n',
        [`${TEST}/data/repository/NovelRepositoryTest.kt`]: 'class NovelRepositoryTest\n',
        [`${TEST}/data/repository/NovelRepositoryRetryTest.kt`]: 'class NovelRepositoryRetryTest\n',
        [`${TEST}/data/repository/ChapterRepositoryTest.kt`]: 'class ChapterRepositoryTest\n',
        [`${TEST}/ExampleGateTest.kt`]: 'class ExampleGateTest\n',
        'src/test/java/com/novelrealm/service/NovelServiceTest.java': 'class NovelServiceTest {}\n',
      },
    )

    assert.deepEqual(run.failures, [
      `N1 ${MAIN}/data/remote/dto/novelDto.kt`,
      `N1 ${MAIN}/ui/readerScreen/Reader.kt`,
      `N2 ${MAIN}/data/repository/Novels.kt`,
      `Q1 ${TEST}/data/repository/ChapterRepositoryTest.kt`,
      'Q1 src/test/java/com/novelrealm/service/NovelServiceTest.java',
    ])
  })

  test('asks the main files a change adds under the role path for a role suffix after a subject, package-info and tests aside', () => {
    const api = 'apps/api/src/main/java/com/novelrealm/module/catalog'
    const run = check(
      'check-naming.mjs',
      { [`${api}/Legacy.java`]: 'class Legacy {}\n' },
      {
        [`${api}/NovelController.java`]: 'class NovelController {}\n',
        [`${api}/LibraryEntryId.java`]: 'class LibraryEntryId {}\n',
        [`${api}/NovelHelper.java`]: 'class NovelHelper {}\n',
        [`${api}/Service.java`]: 'class Service {}\n',
        [`${api}/package-info.java`]: 'package com.novelrealm.module.catalog;\n',
        'apps/api/src/test/java/com/novelrealm/module/catalog/NovelControllerTest.java': 'class NovelControllerTest {}\n',
        'apps/mobile/app/src/main/java/com/novelrealm/mobile/ui/Reader.kt': 'fun Reader() = Unit\n',
      },
      ['--role-suffixes', 'Controller,Service,Id', '--role-path', 'apps/api'],
    )

    assert.deepEqual(run.failures, [`N3 ${api}/NovelHelper.java`, `N3 ${api}/Service.java`])
    assert.match(run.result.failures[0].message, /NovelHelper\.java .*Controller, Service, Id/)
  })

  test('holds each project to the role list of its own pair when the pairs repeat', () => {
    const api = 'apps/api/src/main/java/com/novelrealm/module/catalog'
    const app = 'apps/mobile/app/src/main/java/com/novelrealm/mobile'
    const run = check(
      'check-naming.mjs',
      {},
      {
        [`${api}/NovelController.java`]: 'class NovelController {}\n',
        [`${api}/NovelScreen.java`]: 'class NovelScreen {}\n',
        [`${app}/feature/novel/NovelDetailScreen.kt`]: 'fun NovelDetailScreen() = Unit\n',
        [`${app}/feature/novel/NovelController.kt`]: 'class NovelController\n',
        [`${app}/feature/novel/NovelDates.kt`]: 'val a = 1\n',
        'apps/web/src/main/java/com/novelrealm/web/Whatever.kt': 'val a = 1\n',
      },
      ['--role-suffixes', 'Controller', '--role-path', 'apps/api', '--role-suffixes', 'Screen', '--role-path', 'apps/mobile'],
    )

    assert.deepEqual(run.failures, [`N3 ${api}/NovelScreen.java`, `N3 ${app}/feature/novel/NovelController.kt`, `N3 ${app}/feature/novel/NovelDates.kt`].sort())
    assert.match(run.result.failures.find(({ file }) => file.endsWith('NovelDates.kt')).message, /one of Screen$/)
  })

  test('refuses a role path that follows no role list', () => {
    const refusal = (() => {
      try {
        execFileSync(process.execPath, [join(HERE, '..', 'check-naming.mjs'), '--role-path', 'apps/api', '--base', 'HEAD'], { stdio: 'pipe' })
        return 0
      } catch (error) {
        return error.status
      }
    })()

    assert.equal(refusal, 2)
  })
})

describe('check-folders', () => {
  const options = ['--root-package', 'com/novelrealm/mobile', '--layers', 'data,di,ui', '--entries', 'MainActivity.kt', '--forbid', 'ui:retrofit2,okhttp3', '--forbid', 'data:androidx.compose']
  const many = Object.fromEntries(Array.from({ length: 6 }, (_, index) => [`${MAIN}/ui/reader/F${String(index)}.kt`, 'val a = 1\n']))

  test('judges the layers, the buckets, the size and the shape of the packages a change adds to, and the imports it adds', () => {
    const run = check(
      'check-folders.mjs',
      { ...many, [`${MAIN}/MainActivity.kt`]: 'class MainActivity\n', [`${MAIN}/ui/home/Home.kt`]: 'import retrofit2.Retrofit\n', [`${MAIN}/data/Store.kt`]: 'val a = 1\n' },
      {
        [`${MAIN}/ui/reader/F6.kt`]: 'val a = 1\n',
        [`${MAIN}/domain/Novel.kt`]: 'class Novel\n',
        [`${MAIN}/Helpers.kt`]: 'val a = 1\n',
        [`${MAIN}/ui/util/Dates.kt`]: 'val a = 1\n',
        [`${MAIN}/data/local/Prefs.kt`]: 'import androidx.compose.runtime.State\nval a = 1\n',
        [`${MAIN}/ui/home/Home.kt`]: 'import retrofit2.Retrofit\nimport okhttp3.OkHttpClient\nimport retrofit2x.Other\n',
      },
      options,
    )

    assert.deepEqual(run.failures, [
      `A11 ${MAIN}/Helpers.kt`,
      `A11 ${MAIN}/domain/Novel.kt`,
      `A12 ${MAIN}/data/local/Prefs.kt:1`,
      `A12 ${MAIN}/ui/home/Home.kt:2`,
      `A14 ${MAIN}/ui/reader/F6.kt`,
      `A15 ${MAIN}/data/local/Prefs.kt`,
      `N7 ${MAIN}/ui/util/Dates.kt`,
    ])
  })

  test('takes the file limit, the module roots and the layer folder names of a modular project', () => {
    const api = 'src/main/java/com/novelrealm'
    const files = (folder, count) => Object.fromEntries(Array.from({ length: count }, (_, index) => [`${api}/${folder}/F${String(index)}.java`, 'class F {}\n']))
    const run = check(
      'check-folders.mjs',
      { [`${api}/ApiApplication.java`]: 'class ApiApplication {}\n', ...files('module/account', 11), ...files('module/catalog', 12), ...files('module/catalog/chapter', 2), ...files('module/review', 3) },
      {
        [`${api}/module/account/Profile.java`]: 'class Profile {}\n',
        [`${api}/module/catalog/Genre.java`]: 'class Genre {}\n',
        [`${api}/module/catalog/chapter/block/Block.java`]: 'class Block {}\n',
        [`${api}/module/review/reaction/Reaction.java`]: 'class Reaction {}\n',
        [`${api}/module/review/Review.java`]: 'class Review {}\n',
        [`${api}/module/Stray.java`]: 'class Stray {}\n',
        [`${api}/module/review/controller/ReviewController.java`]: 'class ReviewController {}\n',
        [`${api}/platform/web/ErrorBody.java`]: 'class ErrorBody {}\n',
        [`${api}/platform/security/service/Tokens.java`]: 'class Tokens {}\n',
        [`${api}/platform/storage/internal/Disk.java`]: 'class Disk {}\n',
      },
      [
        ...['--root-package', 'com/novelrealm', '--layers', 'module,platform', '--entries', 'ApiApplication.java', '--max-files', '12', '--module-roots', 'module/*'],
        ...['--forbid-names', 'module:controller,web', '--forbid-names', 'platform:controller,service', '--forbid-names', 'internal'],
      ],
    )

    assert.deepEqual(run.failures, [
      `A14 ${api}/module/catalog/Genre.java`,
      `A15 ${api}/module/Stray.java`,
      `A15 ${api}/module/catalog/chapter/block/Block.java`,
      `A16 ${api}/module/review/controller/ReviewController.java`,
      `A16 ${api}/platform/security/service/Tokens.java`,
      `A16 ${api}/platform/storage/internal/Disk.java`,
    ])
  })

  test('counts no package-info as a source file, and holds a module root to A15 when no module root is given', () => {
    const api = 'src/main/java/com/novelrealm'
    const info = (folder) => ({ [`${api}/${folder}/package-info.java`]: 'package com.novelrealm;\n' })
    const files = (folder, count) => Object.fromEntries(Array.from({ length: count }, (_, index) => [`${api}/${folder}/F${String(index)}.java`, 'class F {}\n']))
    const run = check(
      'check-folders.mjs',
      { [`${api}/ApiApplication.java`]: 'class ApiApplication {}\n', ...info('module/catalog'), ...files('module/catalog/novel', 11), ...info('module/review') },
      {
        ...info('module/catalog/novel'),
        [`${api}/module/catalog/novel/Novel.java`]: 'class Novel {}\n',
        [`${api}/module/catalog/chapter/Chapter.java`]: 'class Chapter {}\n',
        ...info('module/account'),
        [`${api}/module/account/profile/Profile.java`]: 'class Profile {}\n',
        [`${api}/module/review/Review.java`]: 'class Review {}\n',
        [`${api}/module/review/reaction/Reaction.java`]: 'class Reaction {}\n',
      },
      ['--root-package', 'com/novelrealm', '--layers', 'module,platform', '--entries', 'ApiApplication.java', '--max-files', '12'],
    )

    assert.deepEqual(run.failures, [`A15 ${api}/module/review/Review.java`, `A15 ${api}/module/review/reaction/Reaction.java`])
  })
})

describe('check-english', () => {
  test('fails French in the comments, log messages and test names a change adds, and leaves product copy and older lines alone', () => {
    const run = check(
      'check-english.mjs',
      {
        [`${MAIN}/A.kt`]: '// Ancien commentaire avec des accents: é\nval a = 1\n',
        'src/main/java/com/novelrealm/B.java': 'class B {}\n',
      },
      {
        [`${MAIN}/A.kt`]: [
          '// Ancien commentaire avec des accents: é',
          'val a = 1',
          '// Charge la liste des romans pour la bibliothèque',
          '/** The reader keeps its place in the chapter. */',
          '// Matches `le`, `la` and `les` as written by the source',
          '/** The "Afficher les réponses" button, below the « Reçues » tab. */',
          'val title = "Bibliothèque vide pour le moment"',
          'fun load() { Log.d(TAG, "Échec du chargement") ; Log.i(TAG, "Loaded ${count} novels") }',
          'fun warn() = logger.warn { "Pas de chapitre dans la source" }',
          '',
        ].join('\n'),
        'src/main/java/com/novelrealm/B.java': [
          'class B {',
          '  void run() {',
          '    this.log.info("Ingestion terminée: {} chapitres", count);',
          '    log.error("Ingestion failed for novel {}", id);',
          '    throw new IllegalStateException("Le roman est introuvable");',
          '  }',
          '}',
          '',
        ].join('\n'),
        [`${TEST}/ATest.kt`]: [
          'class ATest {',
          '  @Test fun `affiche les chapitres dans l ordre`() = Unit',
          '  @Test fun `shows the chapters in order`() = Unit',
          '  @DisplayName("Retourne une erreur sans jeton")',
          '  @Test fun rejects() = Unit',
          '}',
          '',
        ].join('\n'),
      },
    )

    assert.equal(run.code, 1)
    assert.deepEqual(run.failures, [
      `L1 ${MAIN}/A.kt:3`,
      `L1 ${MAIN}/A.kt:8`,
      `L1 ${MAIN}/A.kt:9`,
      `L1 ${TEST}/ATest.kt:2`,
      `L1 ${TEST}/ATest.kt:4`,
      'L1 src/main/java/com/novelrealm/B.java:3',
    ])
  })
})

describe('check-test-counts', () => {
  const tests = (cases, assertions) =>
    Array.from({ length: cases }, (_, index) => `@Test fun t${String(index)}() { ${'assertEquals(1, 1); '.repeat(assertions)} }`).join('\n')

  test('fails a test file that loses cases or assertions, and lists a deleted one', () => {
    const run = check(
      'check-test-counts.mjs',
      { [`${TEST}/ATest.kt`]: tests(2, 2), [`${TEST}/GoneTest.kt`]: tests(1, 1), [`${MAIN}/A.kt`]: 'val a = 1\n' },
      { [`${TEST}/ATest.kt`]: `${tests(2, 1)}\n// @Test assertEquals(1, 1)\n`, [`${TEST}/GoneTest.kt`]: null },
    )

    assert.equal(run.code, 1)
    assert.deepEqual(run.failures, [`H8 ${TEST}/ATest.kt`])
    assert.deepEqual(run.review, [`H9 ${TEST}/GoneTest.kt`])
  })

  test('lists instead of failing only when the source the test covers shrank, by lines that are not blank', () => {
    const api = 'src/test/java/com/novelrealm/service'
    const apiMain = 'src/main/java/com/novelrealm/service'
    const base = { [`${api}/NovelServiceTest.java`]: tests(2, 1), [`${apiMain}/NovelService.java`]: 'a\nb\n\nc\n', [`${MAIN}/A.kt`]: 'a\n\nb\n' }
    const unrelated = check('check-test-counts.mjs', base, { [`${api}/NovelServiceTest.java`]: tests(1, 1), [`${MAIN}/A.kt`]: 'a\nb\n' })
    const blankOnly = check('check-test-counts.mjs', base, { [`${api}/NovelServiceTest.java`]: tests(1, 1), [`${apiMain}/NovelService.java`]: 'a\nb\nc\n' })
    const covered = check('check-test-counts.mjs', base, { [`${api}/NovelServiceTest.java`]: tests(1, 1), [`${apiMain}/NovelService.java`]: 'a\nb\n' })

    assert.deepEqual(unrelated.failures, [`H8 ${api}/NovelServiceTest.java`])
    assert.deepEqual(blankOnly.failures, [`H8 ${api}/NovelServiceTest.java`])
    assert.deepEqual(covered.failures, [])
    assert.deepEqual(covered.review, [`H8 ${api}/NovelServiceTest.java`])
  })

  test('counts a Java test whose comment holds a wildcard as unchanged', () => {
    const java = 'src/test/java/com/novelrealm/ATest.java'
    const run = check('check-test-counts.mjs', { [java]: tests(2, 1) }, { [java]: `/* Match the /api/* routes. */\n${tests(2, 1)}` })

    assert.equal(run.code, 0)
    assert.deepEqual(run.failures, [])
  })

  test('lists instead of failing when the tests moved to another file of the change', () => {
    const run = check('check-test-counts.mjs', { [`${TEST}/ATest.kt`]: tests(2, 1) }, { [`${TEST}/ATest.kt`]: tests(1, 1), [`${TEST}/BTest.kt`]: tests(1, 1) })

    assert.equal(run.code, 0)
    assert.deepEqual(run.review, [`H8 ${TEST}/ATest.kt`])
  })
})

describe('check-assertions', () => {
  test('lists the non-null assertions and unchecked casts a change adds to main Kotlin sources', () => {
    const run = check(
      'check-assertions.mjs',
      { [`${MAIN}/A.kt`]: 'val old = x!!\n' },
      {
        [`${MAIN}/A.kt`]: 'val old = x!!\nval body = response.body()!!\nval id = args["id"] as String\nval safe = y as? Int\nval text = "a!! as B"\n',
        [`${TEST}/ATest.kt`]: 'val a = b!!\n',
        [`${MAIN}/B.kt`]: 'import a.b.C as D\n',
      },
    )

    assert.equal(run.code, 0)
    assert.deepEqual(run.review, [`T6 ${MAIN}/A.kt:2`, `T6 ${MAIN}/A.kt:3`])
  })
})

describe('check-spacing', () => {
  const kotlin = (...body) => ['package com.novelrealm.mobile', '', 'import a.B', '', 'fun render() {', ...body.map((line) => `    ${line}`), '}', ''].join('\n')

  test('asks for a blank line after a block, before a control step or a return, and before a group of val', () => {
    const source = kotlin('val a = 1', 'if (a > 0) {', '    show(a)', '}', 'show(a)', 'val b = a', 'return')

    assert.deepEqual(
      missingBlankLines(source, 'A.kt').map(({ above }) => above + 1),
      [7, 10, 11, 12],
    )
  })

  test('leaves continuations, branches, lambdas, argument lists and the comments of a step together', () => {
    const source = kotlin(
      'val label = when (kind) {',
      '    Kind.A -> "a"',
      '    else -> "b"',
      '}',
      '    ?: "none"',
      '',
      'items.map { item -> item.name }',
      'Box(',
      '    modifier = Modifier,',
      ')',
      '',
      '// Explains the step.',
      '@Suppress("unused")',
      'if (label.isEmpty()) return',
      'try {',
      '    run()',
      '} catch (error: Exception) {',
      '    fail()',
      '}',
    )

    assert.deepEqual(missingBlankLines(source, 'A.kt').map(({ above }) => above + 1), [20])
    assert.equal(withBlankLines(source, 'A.kt').split('\n')[19], '')
  })

  test('reads no step inside a string, and puts a blank line between the package, the imports and the code', () => {
    const source = ['package a', 'import b.C', 'val text = """', '}', 'return', '"""', ''].join('\n')

    assert.deepEqual(missingBlankLines(source, 'A.kt').map(({ above }) => above + 1), [2, 3])
  })

  test('reads the when of Mockito and the typed declarations of Java as plain statements, and switch as a block', () => {
    const source = [
      'class ATest {',
      '    void stubs() {',
      '        when(a.b()).thenReturn(1);',
      '        when(a.c()).thenReturn(2);',
      '        var d = a.d();',
      '        switch (d) {',
      '            case 1 -> run();',
      '            default -> stop();',
      '        }',
      '    }',
      '}',
      '',
    ].join('\n')

    assert.deepEqual(missingBlankLines(source, 'ATest.java').map(({ above }) => above + 1), [6])
  })

  test('adds every missing blank line once: a second pass finds none', () => {
    const source = kotlin('val a = 1', 'if (a > 0) {', '    show(a)', '}', 'show(a)', 'return')
    const fixed = withBlankLines(source, 'A.kt')

    assert.deepEqual(missingBlankLines(fixed, 'A.kt'), [])
    assert.equal(withBlankLines(fixed, 'A.kt'), fixed)
  })

  test('fails a missing blank line next to a line the change adds, and leaves the older ones to the debt', () => {
    const before = ['class A {', '    fun a() {', '        if (x) {', '            y()', '        }', '        z()', '    }', '}', ''].join('\n')
    const after = before.replace('        z()\n', '        z()\n        if (w) {\n            v()\n        }\n        u()\n')

    assert.deepEqual(check('check-spacing.mjs', { [`${MAIN}/A.kt`]: before }, { [`${MAIN}/A.kt`]: after }).failures, [
      `B1 ${MAIN}/A.kt:10`,
      `B1 ${MAIN}/A.kt:7`,
    ])
  })
})
