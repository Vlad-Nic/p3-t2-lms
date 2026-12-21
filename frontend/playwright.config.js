// Playwright end-to-end tests (real browser -> React -> Spring Boot -> database).
// Before running: start the backend with the dev profile and the demo data loaded
// Playwright starts the Vite dev server
// itself (or reuses one that is already running on port 5173).
//
//   npx playwright install chromium   (once per computer)
//   npm run test:e2e                  (runs the tests, writes playwright-report/)
//   npx playwright show-report        (opens the HTML report)
import { defineConfig, devices } from "@playwright/test";

// E2E_BASE_URL lets a different machine point at another frontend address.
const baseURL = process.env.E2E_BASE_URL ?? "http://localhost:5173";

export default defineConfig({
    testDir: "./e2e",
    // The journeys share one database, so run them one at a time.
    workers: 1,
    fullyParallel: false,
    retries: 0,
    timeout: 30_000,
    reporter: [["list"], ["html", { open: "never", outputFolder: "playwright-report" }]],
    use: {
        baseURL,
        trace: "retain-on-failure",
        video: "retain-on-failure",
        screenshot: "only-on-failure",
    },
    projects: [
        {
            name: "chromium",
            use: {
                ...devices["Desktop Chrome"],
                // Optional: use an already installed Chromium instead of the downloaded one.
                ...(process.env.PW_CHROMIUM_PATH
                    ? { launchOptions: { executablePath: process.env.PW_CHROMIUM_PATH } }
                    : {}),
            },
        },
    ],
    // Start Vite only when no custom address was given.
    webServer: process.env.E2E_BASE_URL
        ? undefined
        : {
            command: "npm run dev",
            url: baseURL,
            reuseExistingServer: true,
            timeout: 60_000,
        },
});
