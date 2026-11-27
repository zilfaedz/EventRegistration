import { defineConfig, devices } from '@playwright/test'

export default defineConfig({
  testDir: './tests',
  use: {
    baseURL: process.env.TEST_FRONTEND_URL || 'http://localhost:5173',
    channel: process.env.TEST_BROWSER_CHANNEL || 'chromium',
    trace: 'retain-on-failure',
    timezoneId: 'America/Los_Angeles',
  },
  projects: [
    { name: 'desktop', use: { ...devices['Desktop Chrome'] } },
    { name: 'mobile', use: { ...devices['Pixel 7'] } },
  ],
})
