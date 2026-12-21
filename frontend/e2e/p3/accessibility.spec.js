import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

const PAGES = [
    { path: "/login", name: "login" },
    { path: "/register", name: "register" },
    { path: "/", name: "home" },
    { path: "/forbidden", name: "forbidden" },
    { path: "/does-not-exist", name: "not found" },
];

for (const { path, name } of PAGES) {
    test(`${name} page has no serious accessibility violations`, async ({ page }) => {
        await page.goto(path);
        await page.waitForLoadState("networkidle");
        const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
        const serious = results.violations.filter((v) => ["serious", "critical"].includes(v.impact));
        expect(serious.map((v) => `${v.id}: ${v.help}`)).toEqual([]);
    });
}
