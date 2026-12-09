import { expect, test } from '@playwright/test';
import { randomUUID } from 'node:crypto';
import { logIn, USERS } from './helpers.js';

// Real HTTP, no mocked requests. Run only against a disposable seeded local DB.
async function api(page, path, expected = 200) {
    const token = await page.evaluate(() => JSON.parse(sessionStorage.getItem('lms.session'))?.accessToken);
    expect(token, 'A real authenticated session is required').toBeTruthy();
    const response = await page.request.get(`/api/v1${path}`, { headers: { Authorization: `Bearer ${token}` } });
    expect(response.status(), path).toBe(expected);
    return expected === 200 ? response.json() : undefined;
}
const button = (page, name) => page.getByRole('button', { name, exact: true });
const card = (page, title) => page.getByRole('article').filter({ has: page.getByRole('heading', { name: title, exact: true }) });
async function confirmClick(page, name) {
    page.once('dialog', dialog => dialog.accept());
    await button(page, name).click();
}

test('M4 real enrollment, assessment, results, history and authorization journey', async ({ page: trainer, browser, baseURL }) => {
    test.setTimeout(180_000);
    const suffix = randomUUID().slice(0, 12);
    const course = `M4 E2E course ${suffix}`;
    const quiz = `M4 E2E assessment ${suffix}`;
    const learnerContext = await browser.newContext({ baseURL });
    const adminContext = await browser.newContext({ baseURL });
    const otherTrainerContext = await browser.newContext({ baseURL });
    try {
        const learner = await learnerContext.newPage();
        const admin = await adminContext.newPage();
        await logIn(admin, USERS.admin);
        const before = await api(admin, '/admin/reports/summary');
        await logIn(trainer, USERS.trainer);
        // Fresh course avoids mutating existing courses, enrollments or assessments.
        await trainer.goto('/courses/manage');
        await trainer.getByRole('link', { name: 'New course' }).click();
        await trainer.getByLabel('Title', { exact: true }).fill(course);
        await trainer.getByLabel('Description', { exact: true }).fill('Disposable M4 browser integration fixture.');
        await trainer.getByLabel('Category', { exact: true }).selectOption({ index: 1 });
        await button(trainer, 'Create course').click();
        await expect(trainer).toHaveURL(/\/courses\/\d+\/edit$/);
        const courseId = Number(new URL(trainer.url()).pathname.split('/')[2]);
        await trainer.getByLabel('New objective').fill('Verify enrollment and assessment integration');
        await button(trainer, 'Add objective').click();
        await expect(trainer.getByRole('status')).toHaveText('Objective added.');
        await expect(trainer.getByRole('listitem').filter({ hasText: 'Verify enrollment and assessment integration' })).toBeVisible();
        await trainer.goto('/courses/manage');
        await button(trainer, `Publish ${course}`).click();
        await expect(trainer.getByRole('status')).toContainText('was published');

        await logIn(learner, USERS.learner);
        const priorEnrollmentNotifications = (await api(learner, '/notifications')).filter(n => n.title === 'Enrolment confirmed').length;
        await learner.goto(`/courses/${courseId}`);
        await confirmClick(learner, 'Enroll now');
        await expect(learner.getByText('Successfully enrolled in the course.')).toBeVisible();
        await learner.reload();
        await expect(learner.getByText('You are already enrolled in this course.')).toBeVisible();
        expect((await api(admin, '/admin/reports/summary')).totalEnrolments).toBe(before.totalEnrolments + 1);
        await learner.getByRole('link', { name: 'Go to My Learning' }).click();
        await expect(card(learner, course)).toBeVisible();

        await trainer.goto('/trainer/assessments');
        await expect(trainer.getByLabel('Course', { exact: true }).locator(`option[value="${courseId}"]`)).toHaveCount(1);
        await trainer.getByLabel('Course', { exact: true }).selectOption(String(courseId));
        await trainer.getByLabel('Assessment title').fill(quiz);
        await button(trainer, 'Create draft').click();
        await expect(trainer.getByRole('heading', { name: quiz, exact: true })).toBeVisible();
        await expect(trainer.getByRole('heading', { name: 'Add a question' })).toBeVisible();
        await trainer.getByLabel('Question text').fill('Choose the correct answer');
        await button(trainer, 'Remove option 4').click();
        await button(trainer, 'Remove option 3').click();
        await expect(button(trainer, 'Remove option 2')).toBeDisabled();
        await trainer.getByLabel('Option 1', { exact: true }).fill('Correct choice');
        await trainer.getByLabel('Option 2', { exact: true }).fill('Incorrect choice');
        await trainer.getByRole('radio', { name: 'Option 1 is correct' }).check();
        await button(trainer, 'Add question').click();
        await expect(trainer.getByText('Question added successfully.')).toBeVisible();
        await confirmClick(trainer, 'Publish assessment');
        await expect(trainer.getByText('Assessment published successfully.')).toBeVisible();
        const published = (await api(admin, '/admin/assessments')).find(a => a.title === quiz && Number(a.courseId) === courseId);
        expect(published).toBeTruthy();
        const assessmentId = published.id;

        await card(learner, course).getByRole('button', { name: 'View assessments' }).click();
        await card(learner, quiz).getByRole('button', { name: 'Start assessment' }).click();
        await expect(button(learner, 'Submit assessment')).toBeDisabled();
        await learner.getByRole('radio', { name: 'Incorrect choice', exact: true }).check();
        await button(learner, 'Submit assessment').click();
        await expect(learner.getByText('Assessment not passed', { exact: true })).toBeVisible();
        await button(learner, 'Retake assessment').click();
        await learner.getByRole('radio', { name: 'Correct choice', exact: true }).check();
        await button(learner, 'Submit assessment').click();
        await expect(learner.getByText('Assessment passed', { exact: true })).toBeVisible();
        await expect(learner.getByText('10/10', { exact: true })).toBeVisible();
        const attempts = (await api(learner, '/attempts')).filter(a => a.assessmentId === assessmentId);
        expect(attempts).toHaveLength(2);
        expect(attempts.map(a => a.score).sort((a,b) => a-b)).toEqual([0,10]);
        const passed = attempts.find(a => a.passed);
        const notificationTitles = (await api(learner, '/notifications')).map(n => n.title);
        expect(notificationTitles.filter(title => title === 'Enrolment confirmed')).toHaveLength(priorEnrollmentNotifications + 1);
        expect(notificationTitles).toContain(`Assessment #${assessmentId} is available`);
        expect(notificationTitles).toContain(`Assessment #${assessmentId} result: passed (10/10)`);
        expect(notificationTitles).toContain(`Assessment #${assessmentId} result: not passed (0/10)`);
        await api(learner, `/assessments/${assessmentId}/results`, 403);
        await api(learner, '/admin/assessments', 403);
        const otherTrainer = await otherTrainerContext.newPage();
        await logIn(otherTrainer, 'trainer2@lms.dev');
        await api(otherTrainer, `/assessments/${assessmentId}/results`, 403);
        const adminResults = await api(admin, `/assessments/${assessmentId}/results`);
        expect(adminResults).toHaveLength(2);
        expect(adminResults.every(a => Boolean(a.learnerName?.trim()))).toBe(true);
        expect((await api(admin, `/results/${passed.id}`)).attempt.score).toBe(10);

        await button(trainer, 'View learner results').click();
        const row = trainer.getByRole('row').filter({ hasText: '10/10 (100%)' });
        await expect(row).toContainText(adminResults.find(a => a.id === passed.id).learnerName);
        await row.getByRole('button', { name: 'View result' }).click();
        await expect(trainer.getByRole('heading', { name: 'Answer breakdown' })).toBeVisible();
        await button(trainer, 'Back to results').click();
        await confirmClick(trainer, 'Close assessment');
        await expect(trainer.getByText('Assessment closed successfully.')).toBeVisible();

        await learner.goto('/my-learning');
        await expect(card(learner, course)).toBeVisible();
        learner.once('dialog', dialog => dialog.accept());
        await card(learner, course).getByRole('button', { name: 'Unenroll' }).click();
        await expect(learner.getByText('Enrollment cancelled successfully.')).toBeVisible();
        await learner.reload();
        await button(learner, 'View assessment history').click();
        const history = learner.getByRole('row').filter({ hasText: quiz });
        await expect(history).toHaveCount(2);
        await expect(history.first()).toContainText(course);
        await history.filter({ hasText: '10/10 (100%)' }).getByRole('button', { name: 'View attempt' }).click();
        await expect(learner.getByRole('heading', { name: 'Answer breakdown' })).toBeVisible();
        await learner.goto(`/courses/${courseId}`);
        await confirmClick(learner, 'Enroll now');
        await expect(learner.getByText('Successfully enrolled in the course.')).toBeVisible();
        await learner.goto('/trainer/assessments');
        await expect(learner).toHaveURL(/\/forbidden$/);
    } finally {
        await learnerContext.close();
        await adminContext.close();
        await otherTrainerContext.close();
    }
});
