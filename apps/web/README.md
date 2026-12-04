# Novel Realm on the web

The web site of Novel Realm, a React 19 application in TypeScript built by Vite. It talks to the Spring Boot API of `apps/api` over `/api/**` with the session cookie, and its interface is in French. The [README](../../README.md) lists what it does; [docs/ARCHITECTURE.md](../../docs/ARCHITECTURE.md#the-web-site) describes its layers and how the API contract reaches its screens.

## Requirements

Node 24, which `mise.toml` pins (`mise install` at the repository root), and the dependencies of this folder, installed with `npm install` here. The development stack runs the site in its own container; the checks, the tests and the build run on the host from `node_modules`.

| | |
|---|---|
| Language | TypeScript 6 in strict mode, React 19 |
| Build | Vite 8, Tailwind CSS 4 through its Vite plugin |
| Libraries | TanStack Query 5 (server state), React Router 7 in data mode, nuqs (state of the URL), zod (untyped data), Radix and shadcn primitives, Motion, Hugeicons |
| Tests | Vitest with jsdom and Testing Library, Playwright |
| Checks | ESLint 10 with typescript-eslint and the local plugin of `eslint/`, ast-grep, Prettier, knip, dependency-cruiser, jscpd |

The exact versions live in `package.json`.

## Run

`mise stack:up` at the repository root serves the site at http://localhost:5173 with hot reload, against the API of the stack. Outside the stack, `npm run dev` starts the same Vite server on the host; it calls the API named by `VITE_API_URL` in `.env.development`, http://localhost:8080.

A production build is `npm run build`, which writes `dist/`; the production image of `Dockerfile` serves it with nginx, which relays `/api/` and `/uploads/` to the API ([docs/CONFIGURATION.md](../../docs/CONFIGURATION.md#compose-files)).

## Check

From the repository root:

| Command | What it runs |
|---|---|
| `mise web:lint` | `tsc -b`, ESLint, the tests of the local ESLint rules and of the ast-grep rules, the folder, naming and ast-grep checks of the change, dependency-cruiser and knip. |
| `mise web:test` | The unit tests with their coverage. |
| `mise web:build` | The API types against the contract, the build, then the bundle budget. |
| `mise web:format` | Prettier on the sources and the tests; `--check` only lists the files it would change. |
| `mise web:api-types` | Regenerates `src/lib/api/schema.d.ts` from `apps/api/openapi.json`; `--check` only tells whether it is current. |
| `mise web:e2e` | The Playwright tests, against the running stack. |

Each task runs a script of `package.json`, which also runs alone from this folder: `npm run typecheck`, `npm run lint`, `npm run lint:rules`, `npm run lint:deps`, `npm run lint:unused`, `npm run lint:duplication`, `npm test`, `npm run test:coverage`, `npm run api:check`, `npm run bundle:check` and `npm run e2e`.

The tools of the checks read their configuration from this folder, which the guard `protected-files` keeps to the owner:

| Configuration | What it configures | Weaver check |
|---|---|---|
| `eslint.config.js`, `eslint/` | ESLint, its local plugin and the limits of `eslint/gates.js` | `web-lint`, `web-lint-rules` |
| `ast-grep/` | The ast-grep rules and their tests | `web-ast-grep`, `web-lint-rules` |
| `tsconfig.*.json` | The TypeScript projects | `web-types` |
| `.prettierrc` | Prettier | `web-format` |
| `.dependency-cruiser.cjs`, `knip.jsonc`, `.jscpd.json` | Import cycles, unused code, duplicated code | `web-cycles`, `web-unused`, `web-duplication` |
| `vitest.config.ts` | The unit tests and the coverage floor of the whole suite, which `mise web:test` applies | `web-tests`, `web-coverage` |
| `bundle-budget.json` | The gzipped ceilings of the bundle | `web-build` |

The folder, naming, ast-grep, comment, English, assertion and test-count checks of a change (`web-folders`, `web-naming`, `web-ast-grep`, `web-comments`, `web-english`, `web-assertions`, `web-test-counts`) run the linters of `tools/ci/linters/web/`, which hold their own lists. `.weaver/project/checks.json` names the rules of each check.

## Structure

The sources live in `src/`, in the layers that [docs/ARCHITECTURE.md](../../docs/ARCHITECTURE.md#the-web-site) describes: `app`, `pages`, `features`, `modules`, `components`, `hooks`, `lib`, with `styles` and `assets`, and `main.tsx` at the root.

Inside a feature, a module or a shared component, the files sit in kind folders, and the suffix of a file names its kind:

| Kind | Folder | Example |
|---|---|---|
| Route modules | `pages/<domain>/` | `pages/catalog/explorer.page.tsx` |
| Components | `ui/` | `ui/history-filters.tsx` |
| Hooks, queries and writes | `hooks/` | `hooks/catalog.queries.ts` |
| Code outside React | `lib/` | `lib/novel-filter.helpers.ts` |
| Types, constants, shared state | `types/`, `constants/`, `state/` | `types/categories.types.ts` |
| Unit tests | `__tests__/unit/`, mirroring `src/` | `__tests__/unit/features/catalog/explorer/hooks/use-explorer-filters.test.ts` |
| End-to-end journeys | `__tests__/e2e/specs/` | `__tests__/e2e/specs/reader.spec.ts` |

The check `web-naming` holds the names (rules `web-kebab-case-file-names`, `web-file-suffix-table` and `web-unit-test-mirrors-source`), with the suffixes of each kind folder listed in `tools/ci/linters/web/check-naming.mjs`; the check `web-folders` holds the folders; the reviewer rule `files-name-their-role` judges that a name fits what the file does.

`src/components/primitives/` holds the shadcn primitives as the shadcn CLI writes them (`components.json` points it there). `src/lib/api/schema.d.ts` is generated by `mise web:api-types`: the check `web-api-types` compares it with the contract, and the guard `protected-files` leaves it to its generator.

## Recipes

### Call an endpoint

1. When the endpoint is new or changed in the API, run `mise api:openapi`, then `mise web:api-types`: the operation appears in `src/lib/api/schema.d.ts`.
2. Read it with `readOptions('/api/chapters/{id}', { path: { id } })` from `src/lib/api/api.query.ts`, declared in the `*.queries.ts` of the feature or module that owns it, or in `src/lib/queries/` when several domains read it.
3. Write with `call('post', '/api/users/me/avatar', { body: { file } })` from `src/lib/api/api.call.ts` inside a `*.mutations.ts`, which updates or invalidates the queries the write changes.
4. A component reads the query through a hook and renders its loading and error states with `AsyncRegion` (`src/components/async-region/`).

### Add a page

1. Add its path to `src/lib/routing/paths.constants.ts`.
2. Write `src/pages/<domain>/<name>.page.tsx`, which exports `Component` and composes the features of the page.
3. Add the route to `src/app/router/routes/app.routes.tsx` with `lazy: () => import('@/pages/<domain>/<name>.page')`, under the middleware branch it needs: visitors, signed-in users or admins.

### Add a feature

1. Create `src/features/<domain>/<feature>/`, where `<domain>` is the API module whose operations it calls.
2. Put its files in the kind folders above, and export what pages use from its `index.ts`.
3. Mirror each source file you test under `__tests__/unit/features/<domain>/<feature>/`.

## Tests

- **Unit tests**, in `__tests__/unit/`, run with Vitest in jsdom. `__tests__/support/` holds what they share: `stub-api.ts` answers `fetch` by route, `render-with-client.tsx` renders with a fresh query client and a memory router, and the fixtures build the bodies of the API from its generated types.
- **End-to-end tests**, in `__tests__/e2e/`, run Playwright against the running development stack, at http://localhost:5173 or at `E2E_BASE_URL`. Each test signs up a fresh account through the API and deletes it afterwards; the reading and review journeys use the first novel of the catalogue that has a chapter, so the stack needs one. Install the browser once with `npx playwright install chromium`.

## Roadmap

[ROADMAP.md](ROADMAP.md) lists ideas for the site by theme and priority. It is a list of ideas, not a commitment.
