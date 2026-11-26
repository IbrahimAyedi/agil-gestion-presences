import { defineConfig } from '@playwright/test'

const demoUrl = 'http://127.0.0.1:4173'
const apiTestUrl = 'http://127.0.0.1:4174'

export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  workers: 3,
  timeout: 45_000,
  reporter: 'list',
  use: {
    baseURL: demoUrl,
    channel: process.env.PLAYWRIGHT_CHANNEL || undefined,
    viewport: { width: 1440, height: 960 },
    trace: 'retain-on-failure',
  },
  webServer: [
    {
      command: 'npm run dev -- --port 4173 --strictPort',
      url: demoUrl, reuseExistingServer: false, timeout: 30_000,
      env: { VITE_MOCK_MODE: 'true' },
    },
    {
      command: 'npm run dev:api -- --port 4174 --strictPort',
      url: apiTestUrl, reuseExistingServer: false, timeout: 30_000,
      env: { VITE_MOCK_MODE: 'false', VITE_API_BASE_URL: '/contrat-provisoire' },
    },
  ],
})
