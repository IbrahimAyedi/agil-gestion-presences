import { defineConfig } from '@playwright/test'

const appUrl = 'http://127.0.0.1:5174'
const apiUrl = process.env.E2E_API_BASE_URL?.trim()

if (!apiUrl) {
  throw new Error('E2E_API_BASE_URL doit être défini (ex: http://127.0.0.1:8081). Aucun fallback vers :8080 n’est autorisé.')
}
if (apiUrl.includes(':8080')) {
  throw new Error('Refus de lancer les tests E2E mutateurs contre le Backend principal (:8080). Utilisez le Backend isolé (:8081).')
}

export default defineConfig({
  testDir: './e2e-fullstack',
  fullyParallel: false,
  workers: 1,
  timeout: 120_000,
  reporter: 'list',
  use: {
    baseURL: appUrl,
    channel: process.env.PLAYWRIGHT_CHANNEL || 'msedge',
    viewport: { width: 1440, height: 900 },
    actionTimeout: 15_000,
    trace: 'off',
    video: 'off',
    screenshot: 'off',
  },
  webServer: {
    command: 'npm run dev:api -- --port 5174 --strictPort',
    url: appUrl,
    reuseExistingServer: false,
    timeout: 30_000,
    env: {
      VITE_MOCK_MODE: 'false',
      VITE_API_BASE_URL: apiUrl,
    },
  },
})
