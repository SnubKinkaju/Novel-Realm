import { defineConfig, mergeConfig } from 'vitest/config'
import viteConfig from './vite.config'

// The plugins and the `@` alias come from vite.config.ts: a second list would let the tests validate code that never ships.
export default mergeConfig(
  viteConfig,
  defineConfig({
    test: {
      coverage: {
        provider: 'v8',
        // json: coverage-final.json, which the coverage of the changed lines reads.
        reporter: ['text', 'lcov', 'json'],
        // A floor, not a target: the whole suite's coverage when it was first measured (71% of lines, 64% of
        // branches), rounded down. Raise it as tests are added; the changed lines are held to more by Weaver's check,
        // which runs related tests only and turns these thresholds off.
        thresholds: { lines: 70, statements: 70, functions: 64, branches: 63 },
        include: ['src/**/*.{ts,tsx}'],
        exclude: [
          'src/main.tsx',
          'src/vite-env.d.ts',
          'src/**/*.types.ts',
          'src/**/index.ts',
          'src/styles/**',
          'src/assets/**',
          // Generated from the OpenAPI document: types only, nothing to run.
          'src/lib/api/schema.d.ts',
        ],
      },
      projects: [
        {
          extends: true,
          test: {
            name: 'unit',
            globals: true,
            environment: 'jsdom',
            testTimeout: 15_000,
            setupFiles: ['./__tests__/setup.ts'],
            include: ['__tests__/unit/**/*.{test,spec}.{ts,tsx}'],
          },
        },
      ],
    },
  }),
)
