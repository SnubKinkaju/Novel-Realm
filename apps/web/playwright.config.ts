import { defineConfig, devices } from '@playwright/test'

// End-to-end tests against the running development stack (`mise stack:up`): the web client at http://localhost:5173
// and the API behind it. There is no `webServer`: a server started here would be a substitute for the stack. Each spec
// creates the state it needs through the API, and one worker keeps them from racing on the same accounts.
export default defineConfig({
  testDir: './__tests__/e2e',
  timeout: 30_000,
  expect: { timeout: 5_000 },
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['list'], ['html', { open: 'never', outputFolder: 'playwright-report' }]],
  outputDir: 'test-results',
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:5173',
    headless: true,
    viewport: { width: 1440, height: 900 },
    screenshot: 'only-on-failure',
    trace: 'on-first-retry',
    video: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
})
