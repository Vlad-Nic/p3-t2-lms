import { expect, test } from "@playwright/test";
import { apiAs, ok, SEED, JAVA_CATEGORY } from "./api.js";

async function openAs(page, actor, path) {
    const user = await ok(await actor.api.get("/api/v1/users/me"));
    await page.addInitScript(session => {
        sessionStorage.setItem("lms.session", JSON.stringify(session));
    }, { accessToken: actor.token, user });
    await page.goto(path);
}

test("M4 trainer creates a quiz, learner enrolls and takes it, trainer views results", async ({ browser }) => {
    test.setTimeout(120000);
    const trainer = await apiAs(SEED.trainer);
    const learner = await apiAs(SEED.learner);
    const trainerPage = await browser.newPage();
    const learnerPage = await browser.newPage();
    // Separate browser contexts prevent role/session leakage.
    try {
        const title = `M4 UI ${Date.now()}`;
        const course = await ok(await trainer.api.post("/api/v1/courses", {
            data: { title, description: "M4 UI integration fixture", categoryId: JAVA_CATEGORY, level: "BEGINNER" }
        }));
        expect(course.status).toBe("DRAFT");
        trainerPage.on("dialog", d => d.accept());
        learnerPage.on("dialog", d => d.accept());
        await openAs(trainerPage, trainer, "/trainer/assessments");
        // The trainer must be able to select their course before it is published.
        await trainerPage.getByLabel("Course", { exact: true }).selectOption(course.id);
        await trainerPage.getByLabel("Assessment title").fill("M4 demo quiz");
        await trainerPage.getByLabel("Description", { exact: true }).fill("Check understanding");
        await trainerPage.getByRole("button", { name: "Create draft" }).click();
        await trainerPage.getByLabel("Question text").fill("Which are Java concepts?");
        await trainerPage.getByLabel("Question type").selectOption("MULTI_CHOICE");
        for (const [index, text] of ["Classes", "Interfaces", "HTML tags", "CSS selectors"].entries())
            await trainerPage.getByRole("textbox", { name: `Option ${index + 1}`, exact: true }).fill(text);
        await trainerPage.getByRole("checkbox", { name: "Option 1 is correct" }).check();
        await trainerPage.getByRole("checkbox", { name: "Option 2 is correct" }).check();
        await trainerPage.getByRole("button", { name: "Add question" }).click();
        await expect(trainerPage.getByText("Question added successfully.")).toBeVisible();
        await ok(await trainer.api.patch(`/api/v1/courses/${course.id}/publish`));
        await trainerPage.getByRole("button", { name: "Publish assessment" }).click();
        await expect(trainerPage.getByText("Assessment published successfully.")).toBeVisible();

        await openAs(learnerPage, learner, "/my-learning");
        await learnerPage.getByRole("button", { name: "Browse published courses" }).click();
        const card = learnerPage.getByRole("article").filter({ has: learnerPage.getByRole("heading", { name: title, exact: true }) });
        await card.getByRole("button", { name: "Enroll now" }).click();
        await expect(card.getByText("Confirmed", { exact: true })).toBeVisible({ timeout: 45000 });
        await card.getByRole("button", { name: "View assessments" }).click();
        await learnerPage.getByRole("button", { name: "Start assessment" }).click();
        await learnerPage.getByRole("checkbox", { name: "Classes" }).check();
        await learnerPage.getByRole("checkbox", { name: "Interfaces" }).check();
        await learnerPage.getByRole("button", { name: "Submit assessment" }).click();
        await expect(learnerPage.getByText("Assessment passed", { exact: true })).toBeVisible();
        await expect(learnerPage.getByText("100%", { exact: true })).toBeVisible();
        await learnerPage.getByRole("button", { name: "Back to assessments" }).click();
        await learnerPage.getByRole("button", { name: "View attempt" }).click();
        await expect(learnerPage.getByText("Assessment passed", { exact: true })).toBeVisible();

        await trainerPage.getByRole("button", { name: "View learner results" }).click();
        await trainerPage.getByRole("button", { name: "View result" }).click();
        await expect(trainerPage.getByText("Assessment passed", { exact: true })).toBeVisible();
    } finally {
        await trainerPage.close();
        await learnerPage.close();
        await trainer.api.dispose();
        await learner.api.dispose();
    }
});
