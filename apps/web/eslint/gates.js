// The lint rules of the web client that the `web-lint` check of .weaver/project/checks.json stands behind. This module
// imports no package: eslint.config.js passes the plugin objects in, so every plugin resolves from the web client's own
// node_modules, package.json and lockfile. No block here configures `no-restricted-syntax` or `no-restricted-imports`.
import { novelrealm } from './rules/index.js'

// index-location: the shared modules that have an `index.ts` entry, besides the features and the modules. Adding one
// is the owner's decision, and the ast-grep rules `index-location` and `no-forwarding` list it too.
const SHARED_MODULES = []

const SONARJS_DECLINED = [
  // Rules held back: noisy on React code, or covered better by TypeScript.
  'sonarjs/no-dead-store',
  'sonarjs/no-alphabetical-sort',
  'sonarjs/no-redundant-optional',
  'sonarjs/no-inverted-boolean-check',
  'sonarjs/function-return-type',
  'sonarjs/no-floating-point-equality',
  'sonarjs/no-unused-vars',
  'sonarjs/publicly-writable-directories',
  'sonarjs/no-os-command-from-path',
  'sonarjs/different-types-comparison',
  // Duplicates of rules active below or in eslint.config.js.
  'sonarjs/todo-tag',
  'sonarjs/fixme-tag',
  'sonarjs/no-parameter-reassignment',
  'sonarjs/deprecation',
  'sonarjs/no-selector-parameter',
  'sonarjs/no-exclusive-tests',
  'sonarjs/no-skipped-tests',
  'sonarjs/assertions-in-tests',
  'sonarjs/no-duplicate-test-title',
  'sonarjs/testing-library-query-assertion',
  'sonarjs/testing-library-prefer-query-by-disappearance',
  // Rules for AWS CDK, which no package here depends on.
  'sonarjs/aws-apigateway-public-api',
  'sonarjs/aws-ec2-rds-dms-public',
  'sonarjs/aws-ec2-unencrypted-ebs-volume',
  'sonarjs/aws-efs-unencrypted',
  'sonarjs/aws-iam-all-privileges',
  'sonarjs/aws-iam-privilege-escalation',
  'sonarjs/aws-iam-public-access',
  'sonarjs/aws-opensearchservice-domain',
  'sonarjs/aws-rds-unencrypted-databases',
  'sonarjs/aws-restricted-ip-admin-access',
  'sonarjs/aws-s3-bucket-granted-access',
  'sonarjs/aws-s3-bucket-insecure-http',
  'sonarjs/aws-s3-bucket-public-access',
  'sonarjs/aws-s3-bucket-versioning',
  'sonarjs/aws-sagemaker-unencrypted-notebook',
  'sonarjs/aws-sns-unencrypted-topics',
  'sonarjs/aws-sqs-unencrypted-queue',
  // Rules for libraries no package here depends on: Vue, Angular, Lodash, jQuery, Axios, DOMPurify, Cypress, Mocha, Chai, Jest.
  'sonarjs/no-mutate-reactive-state-in-updated-hook',
  'sonarjs/no-vue-mixins',
  'sonarjs/no-vue-class-component',
  'sonarjs/no-angular-bypass-sanitization',
  'sonarjs/prefer-native-lodash-alternative',
  'sonarjs/no-debounce-throttle-in-render',
  'sonarjs/memoize-cache-key',
  'sonarjs/avoid-mutating-nested-properties-of-shallow-clones',
  'sonarjs/no-default-utility-imports',
  'sonarjs/prefer-native-jquery-alternative',
  'sonarjs/prefer-native-axios-alternative',
  'sonarjs/dompurify-unsafe-config',
  'sonarjs/prefer-cypress-should',
  'sonarjs/disabled-timeout',
  'sonarjs/chai-determinate-assertion',
  'sonarjs/no-code-after-done',
  'sonarjs/stable-tests',
]

const VAGUE_NAMES = ['info', 'manager', 'tmp', 'temp', 'obj', 'val', 'stuff', 'thing', 'foo']

const NAMING = [
  { selector: 'default', format: ['camelCase'], leadingUnderscore: 'allow' },
  { selector: 'import', format: ['camelCase', 'PascalCase'] },
  { selector: ['function', 'parameter'], format: ['camelCase', 'PascalCase'], leadingUnderscore: 'allow' },
  { selector: 'variable', format: ['camelCase', 'PascalCase'], leadingUnderscore: 'allow' },
  { selector: 'variable', modifiers: ['global', 'const'], format: ['camelCase', 'PascalCase', 'UPPER_CASE'] },
  { selector: ['variable', 'parameter'], modifiers: ['destructured'], format: null },
  { selector: 'typeLike', format: ['PascalCase'] },
  { selector: 'interface', format: ['PascalCase'], custom: { regex: '^I[A-Z]', match: false } },
  // Object and type keys follow what they describe: wire fields, headers, CSS and ARIA attributes.
  { selector: ['objectLiteralProperty', 'objectLiteralMethod', 'typeProperty', 'typeMethod'], format: null },
]

const off = (rules) => Object.fromEntries(rules.map((rule) => [rule, 'off']))

/**
 * @param {object} options
 * @param {string[]} options.files       the type-checked sources
 * @param {string[]} options.appFiles    the application sources
 * @param {string[]} options.testFiles   everything under `__tests__/`
 * @param {string[]} options.specFiles   the Vitest test files
 * @param {string[]} options.configFiles the root tool configs, whose tools require a default export
 * @param {object} options.plugins       { tseslint, sonarjs, stylistic, comments, vitest, testingLibrary }
 */
export function harnessGates({ files, appFiles, testFiles, specFiles, configFiles, plugins }) {
  const { tseslint, sonarjs, stylistic, comments, vitest, testingLibrary } = plugins

  return [
    {
      name: 'harness/gates',
      files,
      extends: [sonarjs.configs.recommended, tseslint.configs.stylisticTypeChecked],
      plugins: { '@stylistic': stylistic, '@eslint-community/eslint-comments': comments, novelrealm },
      rules: {
        // sonarjs-recommended, no-commented-out-code
        ...off(SONARJS_DECLINED),
        'sonarjs/cognitive-complexity': ['error', 12],
        'sonarjs/no-commented-code': 'error',
        // size-and-complexity
        'max-lines': ['error', { max: 300, skipBlankLines: true, skipComments: true }],
        'novelrealm/function-length': ['error', { max: 50, skipBlankLines: true, skipComments: true }],
        'max-statements': ['error', 15],
        'max-depth': ['error', 3],
        'max-params': ['error', 4],
        // padding-lines, declaration-runs, class-member-spacing, braces-on-multi-line, one-idea-per-line, return-early,
        // no-param-reassign, no-console
        '@stylistic/padding-line-between-statements': [
          'error',
          { blankLine: 'always', prev: ['const', 'let'], next: '*' },
          { blankLine: 'any', prev: ['const', 'let'], next: ['const', 'let'] },
          { blankLine: 'always', prev: '*', next: 'return' },
          { blankLine: 'always', prev: 'block-like', next: '*' },
          // A step that opens a block or leaves stands apart, as in the Kotlin and Java of the repository (B1).
          { blankLine: 'always', prev: '*', next: ['if', 'for', 'while', 'do', 'switch', 'try', 'throw', 'function'] },
          { blankLine: 'always', prev: 'import', next: '*' },
          { blankLine: 'any', prev: 'import', next: 'import' },
        ],
        'novelrealm/declaration-run': 'error',
        '@stylistic/lines-between-class-members': ['error', 'always', { exceptAfterSingleLine: true }],
        curly: ['error', 'multi-line'],
        'one-var': ['error', 'never'],
        'no-else-return': ['error', { allowElseIf: false }],
        'no-param-reassign': 'error',
        'no-console': 'error',
        // no-todo-comments
        'no-warning-comments': ['error', { terms: ['todo', 'fixme', 'hack', 'xxx'], location: 'anywhere' }],
        // no-object-literal-assertion, strict-boolean-conditions, exhaustive-switch
        '@typescript-eslint/consistent-type-assertions': ['error', { assertionStyle: 'as', objectLiteralTypeAssertions: 'never' }],
        '@typescript-eslint/strict-boolean-expressions': ['error', { allowString: false, allowNumber: false }],
        // `a || b` on booleans is a logical or, which `??` would break: `false ?? true` is false. Strings and numbers
        // stay checked: an empty string or a zero that means "absent" is written out.
        '@typescript-eslint/prefer-nullish-coalescing': ['error', { ignorePrimitives: { boolean: true } }],
        '@typescript-eslint/switch-exhaustiveness-check': ['error', { considerDefaultExhaustiveForUnions: true }],
        // Its fix turns `value as T` into `value!`, which no-non-null-assertion forbids.
        '@typescript-eslint/non-nullable-type-assertion-style': 'off',
        // suppressions-name-their-rule
        '@eslint-community/eslint-comments/require-description': ['error', { ignore: ['eslint-enable'] }],
        '@eslint-community/eslint-comments/no-unlimited-disable': 'error',
        '@typescript-eslint/ban-ts-comment': [
          'error',
          { 'ts-expect-error': true, 'ts-ignore': true, 'ts-nocheck': true, 'ts-check': false },
        ],
        // no-default-export
        'no-restricted-exports': [
          'error',
          { restrictDefaultExports: { direct: true, named: true, defaultFrom: true, namedFrom: true, namespaceFrom: true } },
        ],
        // rethrow-keeps-cause, no-index-key
        'preserve-caught-error': ['error', { requireCatchParameter: true }],
        'novelrealm/preserve-cause': 'error',
        'novelrealm/no-index-key': 'error',
        // identifier-case, no-vague-names, full-word-names
        '@typescript-eslint/naming-convention': ['error', ...NAMING],
        'id-denylist': ['error', ...VAGUE_NAMES],
        'id-length': ['error', { min: 2, properties: 'never', exceptions: ['_'] }],
      },
    },
    {
      // modules-imported-by-their-entry, dedicated-error-classes
      name: 'harness/app',
      files: appFiles,
      rules: {
        'novelrealm/module-entry-imports': ['error', { sharedModules: SHARED_MODULES }],
        // Tests build plain errors to simulate failures; only application code declares error cases.
        'novelrealm/no-plain-error': 'error',
      },
    },
    {
      name: 'harness/tests',
      files: testFiles,
      rules: {
        // A `describe` body counts as one function.
        'novelrealm/function-length': 'off',
        'max-statements': 'off',
        // A test may assert that a type is refused.
        '@typescript-eslint/ban-ts-comment': [
          'error',
          { 'ts-expect-error': 'allow-with-description', 'ts-ignore': true, 'ts-nocheck': true },
        ],
      },
    },
    {
      // no-focused-or-empty-tests, tests-query-by-role
      name: 'harness/specs',
      files: specFiles,
      extends: [vitest.configs.recommended, testingLibrary.configs['flat/react']],
      rules: {
        'vitest/no-disabled-tests': 'error',
        'vitest/warn-todo': 'error',
        // Type-level assertions and named assertion helpers are assertions too.
        'vitest/expect-expect': ['error', { assertFunctionNames: ['expect', 'expectTypeOf', 'assertType', 'assert*'] }],
        // Vitest's `expect(value, message)` takes a message.
        'vitest/valid-expect': ['error', { maxArgs: 2 }],
        'testing-library/no-debugging-utils': 'error',
        'testing-library/prefer-user-event': 'error',
      },
    },
    {
      name: 'harness/tool-configs',
      files: configFiles,
      rules: { 'no-restricted-exports': 'off' },
    },
  ]
}
