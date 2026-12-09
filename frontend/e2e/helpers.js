// Shared steps for the M2 end-to-end tests.
import { expect } from "@playwright/test";

// Demo accounts from backend/src/main/resources/data-dev.sql (never real people).
export const PASSWORD = "Password123!";
export const USERS = {
    admin: "admin1@lms.dev",
    trainer: "trainer1@lms.dev",
    learner: "learner1@lms.dev",
};

// Logs in through the real login form and waits until the app has left /login.
export async function logIn(page, email) {
    await page.goto("/login");
    await page.getByLabel("Email").fill(email);
    await page.getByLabel("Password").fill(PASSWORD);
    await page.getByRole("button", { name: "Log in" }).click();
    await expect(page).not.toHaveURL(/\/login$/);
}
