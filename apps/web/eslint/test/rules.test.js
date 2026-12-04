import path from 'node:path'
import { after, describe, it } from 'node:test'
import { fileURLToPath } from 'node:url'
import { RuleTester } from 'eslint'
import tseslint from 'typescript-eslint'
import { novelrealm } from '../rules/index.js'

RuleTester.describe = describe
RuleTester.it = it
RuleTester.itOnly = it.only
RuleTester.afterAll = after

const WEB = fileURLToPath(new URL('../..', import.meta.url))

const tester = new RuleTester({
  languageOptions: { parser: tseslint.parser, parserOptions: { ecmaFeatures: { jsx: true } } },
})

const { rules } = novelrealm

describe('novelrealm/declaration-run', () => {
  const glued = (count) => Array.from({ length: count }, (_, index) => `const v${String(index)} = ${String(index)}`).join('\n')

  tester.run('declaration-run', rules['declaration-run'], {
    valid: [glued(5), `${glued(3)}\n\n${glued(3)}`, `function f() {\n${glued(5)}\n}`],
    invalid: [
      { code: glued(6), errors: [{ messageId: 'run', data: { count: '6' } }] },
      { code: `function f() {\n${glued(3)}\nfoo()\n${glued(6)}\n}`, errors: [{ messageId: 'run', line: 6 }] },
      { code: `switch (x) {\n  case 1:\n${glued(6)}\n}`, errors: [{ messageId: 'run' }] },
    ],
  })
})

describe('novelrealm/function-length', () => {
  const body = (count) => Array.from({ length: count }, (_, index) => `  call${String(index)}()`).join('\n')
  const options = [{ max: 3, skipBlankLines: true, skipComments: true }]
  const tooLong = [{ messageId: 'exceed' }]

  tester.run('function-length', rules['function-length'], {
    valid: [
      { code: `function Panel() {\n${body(4)}\n  return <div />\n}`, options },
      { code: `const Panel = () => {\n${body(4)}\n  return ready ? <div /> : null\n}`, options },
      { code: `function Panel() {\n${body(4)}\n  if (!ready) return null\n  return <>{label}</>\n}`, options },
      { code: `function helper() {\n${body(1)}\n}`, options },
      // Blank lines and comment-only lines do not count; an IIFE is not measured.
      { code: `function helper() {\n  // why\n\n  /* more\n     why */\n  call()\n}`, options },
      { code: `;(() => {\n${body(4)}\n})()`, options },
    ],
    invalid: [
      // Hooks, helpers and handlers keep the limit, JSX or not.
      { code: `function useDraft() {\n${body(4)}\n}`, options, errors: tooLong },
      // A line with code and a trailing comment still counts.
      { code: `function helper() {\n  call() // why\n  call() /* why */\n}`, options, errors: tooLong },
      { code: `function render() {\n${body(4)}\n  return <div />\n}`, options, errors: tooLong },
      // Only the component's own returns count, not a nested callback's.
      { code: `function Panel() {\n${body(4)}\n  items.map(() => <li />)\n}`, options, errors: tooLong },
      // A long function inside a component is still measured.
      {
        code: `function Panel() {\n  const run = () => {\n${body(4)}\n  }\n  return <div />\n}`,
        options,
        errors: tooLong,
      },
    ],
  })
})

describe('novelrealm/no-plain-error', () => {
  tester.run('no-plain-error', rules['no-plain-error'], {
    valid: ['throw new InvariantError("missing root")', 'throw new ApiError(status)', 'const error = new DisplayError(code)'],
    invalid: [
      { code: 'throw new Error("boom")', errors: [{ messageId: 'plain', data: { name: 'Error' } }] },
      { code: 'throw TypeError("boom")', errors: [{ messageId: 'plain', data: { name: 'TypeError' } }] },
      {
        code: 'return Promise.reject(new RangeError("boom"))',
        errors: [{ messageId: 'plain' }],
        languageOptions: { parserOptions: { ecmaFeatures: { globalReturn: true } } },
      },
    ],
  })
})

describe('novelrealm/preserve-cause', () => {
  tester.run('preserve-cause', rules['preserve-cause'], {
    valid: [
      'try { run() } catch (cause) { throw new NetworkError(cause) }',
      'try { run() } catch (error) { throw new ApiError(500, { cause: error }) }',
      'try { run() } catch (error) { throw error }',
      'try { run() } catch (error) { throw new Error("left to preserve-caught-error") }',
      'try { run() } catch (error) { items.forEach(() => { throw new DisplayError(code) }) }',
      'throw new DisplayError(code)',
    ],
    invalid: [
      {
        code: 'try { run() } catch (error) { throw new DisplayError(code) }',
        errors: [{ messageId: 'missing', data: { name: 'DisplayError' } }],
      },
      { code: 'try { run() } catch { throw new ApiError(500) }', errors: [{ messageId: 'unbound' }] },
      { code: 'try { run() } catch (error) { if (retry) { throw new ApiError(500) } }', errors: [{ messageId: 'missing' }] },
    ],
  })
})

describe('novelrealm/no-index-key', () => {
  tester.run('no-index-key', rules['no-index-key'], {
    valid: [
      'items.map((item) => <Row key={item.id} />)',
      'Array.from({ length: 3 }, (_, index) => <Skeleton key={index} />)',
      'items.map((item, index) => <Row key={item.ids[index]} />)',
      'items.map((item, index) => <Row key={item.id} position={index} />)',
    ],
    invalid: [
      { code: 'items.map((item, index) => <Row key={index} item={item} />)', errors: [{ messageId: 'index' }] },
      { code: 'items.flatMap((item, i) => [<Row key={`row-${i}`} item={item} />])', errors: [{ messageId: 'index' }] },
      { code: 'Array.from(items, (item, index) => <Row key={index} item={item} />)', errors: [{ messageId: 'index' }] },
    ],
  })
})

describe('novelrealm/module-entry-imports', () => {
  const at = (file) => path.join(WEB, file)
  const options = [{ sharedModules: ['src/lib/dates', 'src/components/ui/tooltip'] }]

  tester.run('module-entry-imports', rules['module-entry-imports'], {
    valid: [
      { code: "import { ExplorerView } from '@/features/catalog/explorer'", filename: at('src/pages/catalog/explorer.page.tsx'), options },
      { code: "import { ExplorerView } from '@/features/catalog/explorer/index'", filename: at('src/app/router.tsx'), options },
      { code: "import { formatRelative } from '@/lib/dates'", filename: at('src/features/catalog/explorer/ui/updated-at.tsx'), options },
      {
        code: "import { chapterRows } from '../lib/chapter-rows.helpers'",
        filename: at('src/features/catalog/explorer/ui/chapter-table.tsx'),
        options,
      },
      { code: "import { paths } from '@/lib/routing/paths.constants'", filename: at('src/pages/ingestion/admin.page.tsx'), options },
      { code: "import { useQuery } from '@tanstack/react-query'", filename: at('src/lib/dates/relative.helpers.ts'), options },
      { code: "const page = import('@/features/catalog/novel-detail')", filename: at('src/app/routes.ts'), options },
      {
        code: "import { usePreferences } from '@/modules/preferences'",
        filename: at('src/features/catalog/explorer/ui/view.tsx'),
        options,
      },
      {
        code: "import { AccentPicker } from '../ui/accent-picker'",
        filename: at('src/modules/preferences/accent/hooks/use-accent.ts'),
        options,
      },
      // A sibling component that is not a module is imported by a relative path.
      {
        code: "import { IconButton } from '../icon-button/icon-button'",
        filename: at('src/components/ui/metric/metric.tsx'),
        options,
      },
    ],
    invalid: [
      {
        code: "import { ExplorerGrid } from '@/features/catalog/explorer/ui/explorer-grid'",
        filename: at('src/pages/catalog/explorer.page.tsx'),
        options,
        errors: [{ messageId: 'entry', data: { module: 'src/features/catalog/explorer' } }],
      },
      {
        code: "import { usePreferences } from '@/modules/preferences/reader-settings/hooks/use-preferences'",
        filename: at('src/app/shell/ui/navbar.tsx'),
        options,
        errors: [{ messageId: 'entry', data: { module: 'src/modules/preferences' } }],
      },
      {
        code: "import { AccentPicker } from '@/modules/preferences/accent/ui/accent-picker'",
        filename: at('src/modules/preferences/reader-settings/ui/reader-settings.tsx'),
        options,
        errors: [{ messageId: 'relative', data: { module: 'src/modules/preferences' } }],
      },
      {
        code: "import { relativeTime } from '../../../lib/dates/relative.helpers'",
        filename: at('src/components/history-row/ui/read-at.tsx'),
        options,
        errors: [{ messageId: 'entry', data: { module: 'src/lib/dates' } }],
      },
      {
        code: "export { TooltipContent } from '@/components/ui/tooltip/components/tooltip-content'",
        filename: at('src/components/forms/help.tsx'),
        options,
        errors: [{ messageId: 'entry' }],
      },
      {
        code: "const page = import('@/features/catalog/novel-detail/ui/novel-detail-view')",
        filename: at('src/app/routes.ts'),
        options,
        errors: [{ messageId: 'entry' }],
      },
      {
        code: "import { chapterRows } from '@/features/catalog/explorer/lib/chapter-rows.helpers'",
        filename: at('src/features/catalog/explorer/ui/chapter-table.tsx'),
        options,
        errors: [{ messageId: 'relative' }],
      },
      {
        code: "import { ChapterList } from '../../../chapter-list'",
        filename: at('src/features/catalog/novel-detail/ledger/ui/novel-chapters.tsx'),
        options,
        errors: [{ messageId: 'alias', data: { module: 'src/features/catalog/chapter-list' } }],
      },
      {
        code: "import { Tooltip } from '../tooltip'",
        filename: at('src/components/ui/metric/metric.tsx'),
        options,
        errors: [{ messageId: 'alias', data: { module: 'src/components/ui/tooltip' } }],
      },
      {
        code: "const page = import('../../features/catalog/novel-detail')",
        filename: at('src/app/router/routes.ts'),
        options,
        errors: [{ messageId: 'alias' }],
      },
    ],
  })
})
