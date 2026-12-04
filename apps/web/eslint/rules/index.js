// The local ESLint rules of the web client, the plugin `novelrealm`. Each has its own name, so no config block ever
// redeclares it: the replace-per-block pitfall of `no-restricted-syntax` and `no-restricted-imports` does not apply.
import { noHandwrittenCatch, noInlineQueryKey, noLocaleDateFormat, noSearchParams } from './conventions.js'
import { declarationRun } from './declaration-run.js'
import { functionLength } from './function-length.js'
import { importBoundaries } from './import-boundaries.js'
import { layerContents } from './layer-contents.js'
import { moduleEntryImports } from './module-entry-imports.js'
import { noIndexKey } from './no-index-key.js'
import { noPlainError } from './no-plain-error.js'
import { preserveCause } from './preserve-cause.js'

export const novelrealm = {
  meta: { name: 'novelrealm' },
  rules: {
    'declaration-run': declarationRun,
    'function-length': functionLength,
    'import-boundaries': importBoundaries,
    'layer-contents': layerContents,
    'module-entry-imports': moduleEntryImports,
    'no-handwritten-catch': noHandwrittenCatch,
    'no-index-key': noIndexKey,
    'no-inline-query-key': noInlineQueryKey,
    'no-locale-date-format': noLocaleDateFormat,
    'no-plain-error': noPlainError,
    'no-search-params': noSearchParams,
    'preserve-cause': preserveCause,
  },
}
