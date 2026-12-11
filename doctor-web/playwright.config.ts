import { defineConfig } from '@playwright/test';
export default defineConfig({
  testDir: './e2e', fullyParallel: false, workers: 1, timeout: 60_000,
  reporter: [['list'], ['html', { outputFolder: '../.cache/e2e-report', open: 'never' }]],
  outputDir: '../.cache/e2e-results',
  use: { baseURL: process.env.WEB_URL || 'http://127.0.0.1:5180', trace: 'retain-on-failure', screenshot: 'only-on-failure', video: 'on' },
});
