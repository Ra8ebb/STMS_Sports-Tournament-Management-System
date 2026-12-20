import { defineConfig, devices } from '@playwright/test';

/**
 * End-to-end tests run in a real browser against the full stack (frontend → backend → PostgreSQL).
 * Start the backend with STMS_DEMO_DATA=true on a fresh database and serve the frontend first
 * (see docs/TESTING_STRATEGY.md). BASE_URL defaults to the Vite preview server.
 * The tests change data (they play the cup final), so run them once per fresh database.
 */
export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  timeout: 45_000,
  reporter: [['list'], ['html', { outputFolder: 'playwright-report', open: 'never' }]],
  use: {
    baseURL: process.env.BASE_URL ?? 'http://localhost:4173',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [
    {
      name: 'desktop-chrome',
      testIgnore: /responsive\.spec\.ts/,
      use: {
        ...devices['Desktop Chrome'],
        launchOptions: process.env.CHROME_PATH ? { executablePath: process.env.CHROME_PATH } : {},
      },
    },
    {
      name: 'mobile',
      testMatch: /responsive\.spec\.ts/,
      use: {
        ...devices['Pixel 7'],
        launchOptions: process.env.CHROME_PATH ? { executablePath: process.env.CHROME_PATH } : {},
      },
    },
  ],
});
