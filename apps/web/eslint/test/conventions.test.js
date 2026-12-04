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
const at = (file) => path.join(WEB, file)
const tester = new RuleTester({ languageOptions: { parser: tseslint.parser } })
const { rules } = novelrealm
const restricted = [{ messageId: 'restricted' }]

describe('novelrealm/no-locale-date-format', () => {
  tester.run('no-locale-date-format', rules['no-locale-date-format'], {
    valid: ['formatRelative(readAt)', 'count.toLocaleString()'],
    invalid: [
      { code: 'readAt.toLocaleDateString()', errors: restricted },
      { code: 'now.toLocaleTimeString("fr")', errors: restricted },
    ],
  })
})

describe('novelrealm/no-handwritten-catch', () => {
  tester.run('no-handwritten-catch', rules['no-handwritten-catch'], {
    valid: ['await mutation.mutateAsync(review)', 'promise.catch(() => undefined)'],
    invalid: [{ code: 'try { save() } catch { rollback() }', errors: restricted }],
  })
})

describe('novelrealm/no-inline-query-key', () => {
  tester.run('no-inline-query-key', rules['no-inline-query-key'], {
    valid: [
      'useQuery(novelQueries.detail(slug))',
      'useQuery({ ...novelQueries.detail(slug), enabled })',
      'client.setQueryData(novelQueries.detail(slug).queryKey, novel)',
    ],
    invalid: [
      { code: "useQuery({ queryKey: ['novel', slug], queryFn })", errors: restricted },
      { code: "useSuspenseQuery({ queryKey: ['novel'], queryFn })", errors: restricted },
      { code: "client.prefetchQuery({ queryKey: ['novel'], queryFn })", errors: restricted },
    ],
  })
})

describe('novelrealm/no-search-params', () => {
  tester.run('no-search-params', rules['no-search-params'], {
    valid: ["const [genre] = useQueryState('genre')", 'new URLSearchParams(location.search)'],
    invalid: [{ code: 'const [params] = useSearchParams()', errors: restricted }],
  })
})

describe('novelrealm/import-boundaries', () => {
  const options = [
    {
      domains: ['catalog', 'library', 'reading'],
      sharedLayers: ['app', 'components', 'hooks', 'lib', 'modules'],
      lowerLayers: ['components', 'hooks', 'lib'],
      topLayers: ['app'],
    },
  ]
  const from = (file, code) => ({ code, filename: at(file), options })

  tester.run('import-boundaries', rules['import-boundaries'], {
    valid: [
      from('src/features/catalog/explorer/ui/explorer-grid.tsx', "import { NovelHero } from '@/features/catalog/novel-detail'"),
      from('src/pages/catalog/explorer.page.tsx', "import { ExplorerGrid } from '@/features/catalog/explorer'"),
      from('src/pages/login/login.page.tsx', "import { ExplorerGrid } from '@/features/catalog/explorer'"),
      from('src/components/poster-card/ui/poster-card.tsx', "import { cn } from '@/lib/styling/class-names'"),
      from('src/features/reading/reader/ui/reader.tsx', "import { useSession } from '@/modules/session'"),
      from('src/app/shell/ui/navbar.tsx', "import { useSession } from '@/modules/session'"),
      from('src/modules/preferences/hooks/use-accent.ts', "import { useSession } from '@/modules/session'"),
      from('src/main.tsx', "import { AppProviders } from './app/bootstrap/app-providers'"),
      from('src/main.tsx', "import { createAppRouter } from '@/app/router/routes/app-router'"),
      from('src/app/router/routes/app-router.tsx', "import { paths } from '@/app/router/constants/paths.constants'"),
      from('src/features/library/shelf-board/ui/shelf.tsx', "import { paths } from '@/lib/routing/paths.constants'"),
    ],
    invalid: [
      {
        ...from('src/features/library/shelf-board/ui/shelf.tsx', "import { NovelHero } from '@/features/catalog/novel-detail'"),
        errors: [{ messageId: 'domain' }],
      },
      {
        ...from('src/pages/reading/history.page.tsx', "import { x } from '../../features/library/shelf-board/ui/shelf'"),
        errors: [{ messageId: 'domain' }],
      },
      {
        ...from('src/components/poster-card/ui/poster-card.tsx', "import { NovelHero } from '@/features/catalog/novel-detail'"),
        errors: [{ messageId: 'shared' }],
      },
      { ...from('src/lib/routing/paths.constants.ts', "const lazy = import('@/features')"), errors: [{ messageId: 'shared' }] },
      {
        ...from('src/modules/session/hooks/use-session.ts', "import { x } from '@/features/catalog/novel-detail'"),
        errors: [{ messageId: 'shared' }],
      },
      {
        ...from('src/components/navbar/ui/navbar.tsx', "import { useSession } from '@/modules/session'"),
        errors: [{ messageId: 'module' }],
      },
      {
        ...from('src/lib/dates/relative.helpers.ts', "import { x } from '../../modules/preferences/lib/accent.helpers'"),
        errors: [{ messageId: 'module' }],
      },
      {
        ...from('src/features/catalog/explorer/ui/explorer-grid.tsx', "import { paths } from '@/app/router/constants/paths.constants'"),
        errors: [{ messageId: 'top', data: { layer: 'app' } }],
      },
      {
        ...from('src/pages/catalog/home.page.tsx', "const shell = import('@/app/shell/ui/app-layout/app-layout')"),
        errors: [{ messageId: 'top' }],
      },
      { ...from('src/components/logo/ui/logo.tsx', "import { x } from '@/app'"), errors: [{ messageId: 'top' }] },
      // Only the entry is exempt, not any file at the root of src/.
      { ...from('src/vite-env.d.ts', "import type { X } from '@/app/router/routes/app-router'"), errors: [{ messageId: 'top' }] },
    ],
  })
})

describe('novelrealm/layer-contents', () => {
  const options = [{ presentation: ['components', 'hooks'], pure: ['lib'] }]
  const from = (file, code) => ({ code, filename: at(file), options })

  tester.run('layer-contents', rules['layer-contents'], {
    valid: [
      from('src/components/async-region/ui/async-region.tsx', "import type { UseQueryResult } from '@tanstack/react-query'"),
      from('src/components/async-region/ui/async-error.tsx', "import { ApiError } from '@/lib/api/api.error'"),
      from('src/components/novel-card/ui/novel-card.tsx', "import type { NovelSummary } from '@/lib/api/schema'"),
      from('src/hooks/use-debounced-value.ts', "import { useEffect, useState } from 'react'"),
      from('src/lib/styling/class-names.ts', "import type { ReactNode } from 'react'"),
      from('src/modules/session/hooks/use-session.ts', "import { useQuery } from '@tanstack/react-query'"),
      from('src/features/catalog/explorer/hooks/use-explorer.queries.ts', "import { readOptions } from '@/lib/api/api.query'"),
    ],
    invalid: [
      {
        ...from('src/components/shelf/ui/use-shelf.ts', "import { useQuery } from '@tanstack/react-query'"),
        errors: [{ messageId: 'data' }],
      },
      {
        ...from('src/hooks/use-session.ts', "import { sessionQueries } from '@/lib/queries/session.queries'"),
        errors: [{ messageId: 'data' }],
      },
      {
        ...from('src/components/genre-bar/ui/genre-bar.tsx', "import { call } from '../../../lib/api/api.call'"),
        errors: [{ messageId: 'data' }],
      },
      { ...from('src/lib/dates/relative.helpers.ts', "import { createElement } from 'react'"), errors: [{ messageId: 'react' }] },
      { ...from('src/lib/styling/portal.ts', "import { createPortal } from 'react-dom'"), errors: [{ messageId: 'react' }] },
    ],
  })
})
