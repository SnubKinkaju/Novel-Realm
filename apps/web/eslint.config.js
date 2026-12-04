import js from '@eslint/js'
import comments from '@eslint-community/eslint-plugin-eslint-comments'
import stylistic from '@stylistic/eslint-plugin'
import tanstackQuery from '@tanstack/eslint-plugin-query'
import vitest from '@vitest/eslint-plugin'
import jsxA11y from 'eslint-plugin-jsx-a11y'
import reactHooks from 'eslint-plugin-react-hooks'
import reactRefresh from 'eslint-plugin-react-refresh'
import sonarjs from 'eslint-plugin-sonarjs'
import testingLibrary from 'eslint-plugin-testing-library'
import { defineConfig, globalIgnores } from 'eslint/config'
import globals from 'globals'
import tseslint from 'typescript-eslint'
import { harnessGates } from './eslint/gates.js'
import { novelrealm } from './eslint/rules/index.js'

// The conventions of the web client are rules of the local `novelrealm` plugin (eslint/rules/), each with its own name
// and its reasons. This file only says which files each rule covers, and the exceptions.

// The domains of src/features/ and src/pages/: the business modules of the API, so that the contract, the API and both
// clients share one map.
const DOMAINS = ['account', 'catalog', 'library', 'reading', 'review', 'discussion', 'passage', 'activity', 'notification', 'ingestion']

// The layers every domain shares: none of them imports a feature.
const SHARED_LAYERS = ['app', 'components', 'hooks', 'lib', 'modules']

// The layers below the modules: what needs a module's state belongs in that module.
const LOWER_LAYERS = ['components', 'hooks', 'lib']

// The layer that assembles the others: nothing outside it imports it but main.tsx.
const TOP_LAYERS = ['app']

// SonarJS rules for the code of a Node server, which a browser client has none of.
const SERVER_SIDE_SONARJS = [
  'sonarjs/cors',
  'sonarjs/csrf',
  'sonarjs/cookie-no-httponly',
  'sonarjs/insecure-cookie',
  'sonarjs/session-regeneration',
  'sonarjs/x-powered-by',
  'sonarjs/content-length',
  'sonarjs/file-uploads',
  'sonarjs/file-permissions',
  'sonarjs/no-session-cookies-on-static-assets',
  'sonarjs/content-security-policy',
  'sonarjs/no-mime-sniff',
  'sonarjs/no-referrer-policy',
  'sonarjs/strict-transport-security',
  'sonarjs/xml-parser-xxe',
  'sonarjs/sql-queries',
  'sonarjs/unverified-certificate',
  'sonarjs/unverified-hostname',
  'sonarjs/weak-ssl',
  'sonarjs/encryption-secure-mode',
  'sonarjs/no-weak-cipher',
  'sonarjs/no-weak-keys',
  'sonarjs/insecure-jwt-token',
  'sonarjs/disabled-auto-escaping',
  'sonarjs/dynamically-constructed-templates',
  'sonarjs/production-debug',
  'sonarjs/hardcoded-secret-signatures',
  'sonarjs/review-blockchain-mnemonic',
]

// The shadcn primitives, vendored as the shadcn CLI writes them: they co-export their `*Variants` beside the component.
const SHADCN_PRIMITIVES = 'src/components/primitives/*.{ts,tsx}'

export default defineConfig([
  // `coverage` too: the HTML report vendors scripts carrying `eslint-disable`, which `--max-warnings 0` turns into a
  // failure. `schema.d.ts` is generated from the API's OpenAPI document (npm run api:types).
  globalIgnores(['dist', 'coverage', 'playwright-report', 'test-results', 'src/lib/api/schema.d.ts']),
  {
    files: ['**/*.{ts,tsx}'],
    extends: [
      js.configs.recommended,
      tseslint.configs.strictTypeChecked,
      reactHooks.configs.flat.recommended,
      reactRefresh.configs.vite,
      jsxA11y.flatConfigs.strict,
      tanstackQuery.configs['flat/recommended'],
    ],
    languageOptions: {
      globals: globals.browser,
      parserOptions: {
        projectService: true,
        tsconfigRootDir: import.meta.dirname,
      },
    },
    plugins: { novelrealm },
    rules: {
      'novelrealm/no-locale-date-format': 'error',
      'novelrealm/no-inline-query-key': 'error',
      'novelrealm/no-search-params': 'error',
    },
  },
  ...harnessGates({
    files: ['**/*.{ts,tsx}'],
    appFiles: ['src/**/*.{ts,tsx}'],
    testFiles: ['__tests__/**/*.{ts,tsx}'],
    specFiles: ['__tests__/unit/**/*.{test,spec}.{ts,tsx}'],
    configFiles: ['*.config.ts'],
    plugins: { tseslint, sonarjs, stylistic, comments, vitest, testingLibrary },
  }),
  {
    files: ['**/*.{ts,tsx}'],
    rules: Object.fromEntries(SERVER_SIDE_SONARJS.map((rule) => [rule, 'off'])),
  },
  {
    // A swallowed error is an invisible read failure.
    files: ['src/{pages,features,modules}/**/*.{ts,tsx}'],
    rules: { 'novelrealm/no-handwritten-catch': 'error' },
  },
  {
    files: ['src/**/*.{ts,tsx}'],
    rules: {
      'novelrealm/import-boundaries': [
        'error',
        { domains: DOMAINS, sharedLayers: SHARED_LAYERS, lowerLayers: LOWER_LAYERS, topLayers: TOP_LAYERS },
      ],
    },
  },
  {
    // components/ and hooks/ read no data, and lib/ stays plain TypeScript.
    files: ['src/**/*.{ts,tsx}'],
    rules: { 'novelrealm/layer-contents': ['error', { presentation: ['components', 'hooks'], pure: ['lib'] }] },
  },
  {
    // Route middleware signals a redirect by throwing a Response: React Router's control-flow contract, not an error
    // abused as one. Scoped to the app shell so that nothing else gains the licence.
    files: ['src/app/**/*.{ts,tsx}'],
    rules: {
      '@typescript-eslint/only-throw-error': ['error', { allow: [{ from: 'lib', name: 'Response' }] }],
    },
  },
  {
    files: [SHADCN_PRIMITIVES],
    rules: { 'react-refresh/only-export-components': 'off' },
  },
])
