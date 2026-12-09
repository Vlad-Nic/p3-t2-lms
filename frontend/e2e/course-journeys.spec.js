// The main Module 2 user journeys, end to end.
import { expect, test } from "@playwright/test";
import { logIn, USERS } from "./helpers.js";

// Learner -> browse catalogue -> search -> open a course's details.
test("learner browses the catalogue, searches and opens a course", async ({ page }) => {
    await logIn(page, USERS.learner);
    await page.goto("/courses");

    await expect(page.getByRole("heading", { level: 1, name: "Course catalogue" })).toBeVisible();
    const cards = page.getByRole("article");
    await expect(cards.first()).toBeVisible();

    // Open the first course and check the details page shows what you will learn.
    const firstTitle = (await cards.first().getByRole("heading").textContent()).trim();
    await page.getByRole("searchbox", { name: "Search courses" }).fill(firstTitle);
    await expect(page.getByRole("link", { name: firstTitle })).toBeVisible();
    await page.getByRole("link", { name: firstTitle }).click();

    await expect(page).toHaveURL(/\/courses\/\d+$/);
    await expect(page.getByRole("heading", { level: 1, name: firstTitle })).toBeVisible();
    await expect(page.getByRole("heading", { name: "What you will learn" })).toBeVisible();
});

// Trainer -> create course -> add objective -> publish -> learner can see it.
test("trainer creates and publishes a course that learners can then find", async ({ page, browser }) => {
    // A unique title so the test can run again on the same database.
    const title = `E2E Course ${Date.now()}`;

    await logIn(page, USERS.trainer);
    await page.goto("/courses");
    await page.getByRole("link", { name: "Manage my courses" }).click();
    await expect(page).toHaveURL(/\/courses\/manage$/);

    await page.getByRole("link", { name: "New course" }).click();
    await page.getByLabel("Title").fill(title);
    await page.getByLabel("Description").fill("Created by the Playwright end-to-end test.");
    // Pick the first real category (index 0 is "No category yet").
    await page.getByLabel("Category").selectOption({ index: 1 });
    await page.getByRole("button", { name: "Create course" }).click();

    // Saving opens the edit page of the new DRAFT course.
    await expect(page).toHaveURL(/\/courses\/\d+\/edit$/);
    await page.getByLabel("New objective").fill("Explain what an end-to-end test checks");
    await page.getByRole("button", { name: "Add objective" }).click();
    await expect(page.getByText("Explain what an end-to-end test checks")).toBeVisible();

    // Publish it from the management list.
    await page.goto("/courses/manage");
    await page.getByRole("button", { name: `Publish ${title}` }).click();
    await expect(page.getByRole("status")).toContainText("was published");

    // A learner, in a separate browser session, now finds it in the catalogue.
    const learnerContext = await browser.newContext();
    const learnerPage = await learnerContext.newPage();
    await logIn(learnerPage, USERS.learner);
    await learnerPage.goto("/courses");
    await learnerPage.getByRole("searchbox", { name: "Search courses" }).fill(title);
    await expect(learnerPage.getByRole("link", { name: title })).toBeVisible();
    await learnerContext.close();
});

// A learner cannot open the trainer pages.
test("learner is sent to the Forbidden page for course management", async ({ page }) => {
    await logIn(page, USERS.learner);
    await page.goto("/courses");
    await expect(page.getByRole("link", { name: "Manage my courses" })).toHaveCount(0);

    await page.goto("/courses/manage");
    await expect(page).toHaveURL(/\/forbidden$/);
});

// An admin manages categories (add, then see it in the list).
test("admin adds a category on the categories page", async ({ page }) => {
    const name = `E2E Cat ${Date.now()}`;

    await logIn(page, USERS.admin);
    await page.goto("/courses/manage");
    await page.getByRole("link", { name: "Manage categories" }).click();
    await expect(page).toHaveURL(/\/courses\/categories$/);

    const addForm = page.getByRole("form", { name: "New category" });
    await addForm.getByLabel("Name").fill(name);
    await addForm.getByRole("button", { name: /add/i }).click();
    await expect(page.getByText(name).first()).toBeVisible();
});
