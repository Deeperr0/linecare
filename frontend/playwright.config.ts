import { defineConfig } from '@playwright/test'

const port = 18080

/** Real browser, real server, local emulators. Start it with scripts/test.sh. */
export default defineConfig({
  testDir: 'e2e',
  // They share one database, but each test uses its own line and reason.
  fullyParallel: true,
  workers: 2,
  timeout: 90_000,
  // A server that has just started needs a few seconds for its first answers.
  expect: { timeout: 15_000 },
  forbidOnly: !!process.env.CI,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: `http://127.0.0.1:${port}`,
    // The Chrome that is already installed, so nothing has to be downloaded.
    channel: 'chrome',
    actionTimeout: 10_000,
    trace: 'retain-on-failure',
  },
  webServer: {
    command: 'node ../scripts/demo-data.mjs --local && ../scripts/backend-local.sh',
    env: { PORT: String(port) },
    reuseExistingServer: !process.env.CI,
    url: `http://127.0.0.1:${port}/actuator/health`,
    timeout: 120_000,
    gracefulShutdown: { signal: 'SIGTERM', timeout: 5_000 },
  },
})
