# The web site

The web site in `apps/web` is a React 19 application in TypeScript, built by Vite. TanStack Query holds the server state, React Router 7 routes it in data mode, nuqs keeps the state of the URL, zod parses the data the contract leaves untyped (the error bodies, the reader settings stored with the account, the signals of the notification stream) and Tailwind CSS 4 with the shadcn primitives styles it. It covers part of what the app does: the catalogue, the page of a novel, the library, the reader, the history, the bell, the profile and the admin page of the ingestion, with a sign-in by email or by Google. This page describes how its code is organised and how the contract reaches a screen; [apps/web/README.md](../../apps/web/README.md) says how to run and test it.

## Layers

The sources live in `src/`, with `main.tsx`, the entry `index.html` loads, and `vite-env.d.ts`, the types of Vite, at its root. The following table gives what each layer holds:

| Layer | Holds |
|---|---|
| `app` | The start of the application (`bootstrap/`: the query client and the providers), the router (`router/`: the route tree, the session middleware, the error boundaries) and the shell (`shell/`: the layout, the navigation bar, the footer). |
| `pages/<domain>` | One route module per page, `<name>.page.tsx`, which the router loads lazily and which composes features. |
| `features/<domain>/<feature>` | The screens and their parts, grouped by domain: `account`, `catalog`, `ingestion`, `library`, `notification` and `reading`. `features/catalog/novel-detail` and `features/reading/reader` are examples. |
| `modules/<subject>` | What no domain owns and several need, each behind an `index.ts` entry: `session` (the current user, sign-in and sign-out), `login` (the sign-in and sign-up forms), `preferences` (the accent, the theme and the reader settings stored with the account), `shelving` (a novel's place in the library), `reading-progress` (progress, favourites, history and statistics of reading), `notifications` (the bell and its stream) and `reviews`. |
| `components/<subject>` | Presentational components, such as `async-region`, `novel-cover`, `poster-card`, `popover-panel`, `select-menu`, `star-rating` or `view-toggle`; `components/primitives/` holds the shadcn primitives as the shadcn CLI writes them. |
| `hooks` | Hooks of the interface, such as `use-dismiss`. |
| `lib/<subject>` | Code outside React: the API transport (`api/`), the queries several domains read (`queries/`), the route paths (`routing/`), the configuration (`config/`) and helpers for dates, errors, media, novels, storage, styling and the DOM. |
| `styles` | The stylesheet `index.css` and its tokens, which [Design system](../design/design-system.md) describes. |

A domain is named after a business module of the API. `eslint.config.js` lists ten such domains for the rule `web-no-cross-domain-imports`, and six of them have features today; the reviews, for example, live in the module `reviews` rather than in a domain of their own.

The following diagram shows how the layers import each other. Each arrow goes to the next layer down that a layer imports; a layer also imports layers further down, such as `app` importing `lib`, which the diagram leaves out for clarity.

```mermaid
flowchart TB
  accTitle: Layers of the web site
  accDescr: main.tsx starts app, which loads the pages. Pages compose features, which use modules. Modules use components, which use hooks and lib. The API transport in lib is typed by the generated schema.
  main["main.tsx"] --> app["app"]
  app --> pages["pages"]
  pages --> features["features"]
  features --> modules["modules"]
  modules --> components["components"]
  components --> hooks["hooks"]
  components --> lib["lib"]
  lib --> schema["lib/api/schema.d.ts"]
```

The Weaver check `web-lint` holds these imports with the rules `web-app-imported-by-main-only`, `web-shared-layers-import-no-feature`, `web-modules-imported-by-their-entry`, `web-module-boundaries`, `web-layers-read-what-they-name` and `web-no-cross-domain-imports`, and the check `web-cycles` holds `web-no-import-cycle` with dependency-cruiser. The other checks whose name starts with `web-` run the remaining tools, among them ast-grep, knip, jscpd and the bundle budget, and [Configuration](../operations/configuration.md#the-web-site-build) lists each tool with its check.

## Folders inside a feature

Inside a feature, a module or a shared component, files sit in kind folders, and the suffix of a file names its kind, such as `catalog.queries.ts` in `hooks/` or `novel-filter.helpers.ts` in `lib/`. A large feature first splits into subjects, each with its own kind folders: `features/reading/reader` holds `chrome`, `position`, `screen`, `settings` and `text`. Tests live outside `src/`, in `__tests__/`.

The following table gives where each kind of file lives, with an example from the code:

| Kind | Folder | Example |
|---|---|---|
| Route modules | `pages/<domain>/` | `pages/catalog/explorer.page.tsx` |
| Components | `ui/` | `features/reading/history/ui/history-filters.tsx` |
| Hooks, queries and writes | `hooks/` | `features/catalog/explorer/hooks/catalog.queries.ts` |
| Code outside React | `lib/` | `features/reading/history/lib/novel-filter.helpers.ts` |
| Types, constants, shared state | `types/`, `constants/`, `state/` | `features/library/categories/types/categories.types.ts` |
| Unit tests | `__tests__/unit/`, mirroring `src/` | `__tests__/unit/features/catalog/explorer/hooks/use-explorer-filters.test.ts` |
| End-to-end journeys | `__tests__/e2e/specs/` | `__tests__/e2e/specs/reader.spec.ts` |

The Weaver check `web-folders` holds the layers and the folders (rules `web-closed-layer-list`, `web-layers-hold-what-they-name`, `web-one-name-per-folder-kind`, `web-index-only-as-module-entry`, `web-six-files-per-folder`, `web-files-or-folders-not-both` and `web-no-bucket-folder`), and the check `web-naming` the names (rules `web-kebab-case-file-names`, `web-file-suffix-table` and `web-unit-test-mirrors-source`), with the suffixes of each kind folder listed in `tools/ci/linters/web/check-naming.mjs`. The reviewer rules `web-folders-name-a-subject` and `files-name-their-role` judge what the checks cannot, such as whether a name fits what the file does. Two places follow their generator: `src/components/primitives/` is written by the shadcn CLI, which `components.json` points there, and `src/lib/api/schema.d.ts` by `mise web:api-types`.

## From the contract to a screen

The contract reaches a screen in three steps. `src/lib/api/` is a thin typed transport over `fetch`: `call(method, path, options)` takes its path, parameters, body and response types from `schema.d.ts`, which `mise web:api-types` generates from `apps/api/openapi.json`, sends the request with the session cookie and turns a failure into an `ApiError`; `readOptions(path, options)` builds the TanStack Query definition of a `GET`, keyed on the path and its parameters, so two reads of one operation share one cache entry wherever they are declared. A feature or a module declares its reads in a `*.queries.ts` beside the operations it calls, or in `src/lib/queries/` when several domains read them, and its writes in a `*.mutations.ts`, which update or invalidate the reads they change. A component reads through a hook and renders its loading and error states with `AsyncRegion` from `src/components/async-region/`.

The session cookie is the only credential of the site. The API renews it on its own, so the transport never retries a request to refresh a token, and `openEventStream` in `src/lib/api/` opens a stream of server-sent events with the same cookie, which the module `notifications` uses for the live bell. [The API contract](contract.md) explains how the contract and its types are produced, and [Add an endpoint](../contributing/add-an-endpoint.md) walks through a new operation from the API to both clients.

The rule `web-query-keys-beside-fetchers` of the check `web-lint` and the reviewer rules `web-api-from-contract`, `web-external-data-parsed` and `web-no-server-state-copies` hold this path. The check `web-api-types` fails when `schema.d.ts` is behind the contract.

## Routes

`src/lib/routing/paths.constants.ts` lists the paths of the site, and `src/app/router/routes/app.routes.tsx` builds the route tree from them. The tree has three branches, each guarded by a middleware of `src/app/router/middleware/session.middleware.ts` that reads the cached session: the sign-in pages for visitors, the pages of a signed-in member inside the shell and the reader on a page of its own. Any other path leads home.

The following table gives each route, its page and the branch that guards it:

| Path | Page | Branch |
|---|---|---|
| `/login`, `/register` | `pages/auth/login.page.tsx`, `register.page.tsx` | visitors; a signed-in member goes to the library |
| `/` | `pages/catalog/home.page.tsx` | signed in, inside the shell |
| `/explorer` | `pages/catalog/explorer.page.tsx` | signed in, inside the shell |
| `/novels` | `pages/library/library.page.tsx` | signed in, inside the shell |
| `/novels/:id` | `pages/catalog/novel-detail.page.tsx` | signed in, inside the shell |
| `/historique` | `pages/reading/history.page.tsx` | signed in, inside the shell |
| `/notifications` | `pages/notification/notifications.page.tsx` | signed in, inside the shell |
| `/profil` | `pages/account/profile.page.tsx` | signed in, inside the shell |
| `/admin` | `pages/ingestion/admin.page.tsx` | signed in as an administrator, inside the shell |
| `/novels/:novelId/chapters/:chapterId` | `pages/reading/chapter-reader.page.tsx` | signed in, outside the shell |

The middleware serves the visitor's comfort only: it sends a signed-out visitor to the sign-in page and a member who is not an administrator away from `/admin`, while the API refuses on its own what a session may not do. The paths are those the site has always had, some of them French such as `/profil` and `/historique`, and `/profil` is where the Google sign-in of the API sends the member back; the reviewer rule `web-routes-keep-their-paths` keeps them. [Security and privacy](security.md) explains the Google sign-in and the administrators.
