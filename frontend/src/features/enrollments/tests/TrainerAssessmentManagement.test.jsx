import { render, screen, fireEvent, waitFor, act } from '@testing-library/react';
import TrainerAssessmentsPage from '../pages/TrainerAssessmentsPage.jsx';
import { assessmentService as api } from '../services/assessmentService.js';

jest.mock('../../../config/apiConfig.js', () => ({ USE_MOCK_API: true }));
jest.mock('../services/assessmentService.js', () => ({
    assessmentService: Object.fromEntries([
        'getCourseAssessments', 'getAssessment', 'updateAssessment', 'deleteAssessment',
        'publishAssessment', 'closeAssessment', 'addQuestion', 'updateQuestion', 'deleteQuestion',
        'addOption', 'updateOption', 'deleteOption', 'createAssessment'
    ].map(name => [name, jest.fn()]))
}));

const draft = { id: 9, courseId: 101, title: 'Practice quiz', description: 'Practice', passingPercentage: 70, status: 'DRAFT' };
const option = { id: 21, questionId: 11, optionText: 'First answer', correct: true, displayOrder: 1 };
const question = { id: 11, assessmentId: 9, questionText: 'First question?', points: 10, displayOrder: 1, options: [option] };
const click = name => fireEvent.click(screen.getByRole('button', { name }));
const change = (label, value) => fireEvent.change(screen.getByLabelText(label), { target: { value } });
async function open(status = 'DRAFT') {
    const assessment = { ...draft, status };
    api.getCourseAssessments.mockResolvedValue([assessment]);
    api.getAssessment.mockResolvedValue({ assessment, questions: [question] });
    render(<TrainerAssessmentsPage />);
    fireEvent.click(await screen.findByRole('button', { name: 'View details' }));
    await screen.findByRole('heading', { name: draft.title, level: 2 });
}
beforeEach(() => { jest.resetAllMocks(); jest.spyOn(window, 'confirm').mockReturnValue(true); });
afterEach(() => jest.restoreAllMocks());

test('edits draft metadata and synchronizes the list', async () => {
    await open();
    const updated = { ...draft, title: 'Updated quiz' };
    api.updateAssessment.mockResolvedValue(updated);
    click('Edit assessment'); change('Assessment title', updated.title); click('Save changes');
    await screen.findByRole('heading', { name: updated.title, level: 2 });
    expect(api.updateAssessment).toHaveBeenCalledWith(9, { title: updated.title, description: 'Practice', passingPercentage: 70 });
    click('Back to assessments');
    expect(screen.getByRole('heading', { name: updated.title, level: 3 })).toBeInTheDocument();
    expect(api.getCourseAssessments).toHaveBeenCalledTimes(1);
});
test('rejects fractional passing percentages when editing a draft', async () => {
    await open(); click('Edit assessment'); change('Passing percentage', '75.5'); click('Save changes');
    expect(screen.getByText('Passing percentage must be a whole number.')).toBeInTheDocument();
    expect(api.updateAssessment).not.toHaveBeenCalled();
});
test('cancels editing without a mutation', async () => {
    await open(); click('Edit assessment'); change('Assessment title', 'Unsaved'); click('Cancel');
    expect(api.updateAssessment).not.toHaveBeenCalled();
    expect(screen.queryByRole('heading', { name: 'Edit assessment' })).not.toBeInTheDocument();
});
test('preserves edit input after failure', async () => {
    await open(); api.updateAssessment.mockRejectedValue(new Error('Update failed.'));
    click('Edit assessment'); change('Assessment title', 'Unsaved'); click('Save changes');
    expect(await screen.findByRole('alert')).toHaveTextContent('Update failed.');
    expect(screen.getByLabelText('Assessment title')).toHaveValue('Unsaved');
});
test('deletes confirmed drafts and removes them from the list', async () => {
    await open(); api.deleteAssessment.mockResolvedValue(undefined); click('Delete assessment');
    await screen.findByRole('heading', { name: 'No assessments yet.' });
    expect(api.deleteAssessment).toHaveBeenCalledWith(9);
});
test('does not delete if confirmation is cancelled', async () => {
    await open(); window.confirm.mockReturnValue(false); click('Delete assessment');
    expect(api.deleteAssessment).not.toHaveBeenCalled();
});
test('keeps draft after deletion fails', async () => {
    await open(); api.deleteAssessment.mockRejectedValue(new Error('Delete failed.')); click('Delete assessment');
    expect(await screen.findByRole('alert')).toHaveTextContent('Delete failed.');
    expect(screen.getByRole('button', { name: 'Delete assessment' })).toBeEnabled();
});
test.each(['PUBLISHED', 'CLOSED'])('hides mutation controls for %s assessments', async status => {
    await open(status);
    for (const name of ['Edit assessment', 'Delete assessment', 'Edit question', 'Delete question', 'Add option', 'Edit option', 'Delete option', 'Add question', 'Publish assessment']) {
        expect(screen.queryByRole('button', { name })).not.toBeInTheDocument();
    }
    if (status === 'PUBLISHED') expect(screen.getByRole('button', { name: 'Close assessment' })).toBeEnabled();
    else expect(screen.queryByRole('button', { name: 'Close assessment' })).not.toBeInTheDocument();
});
test.each([['DRAFT', 'Publish assessment', 'publishAssessment', 'PUBLISHED', 'Published'], ['PUBLISHED', 'Close assessment', 'closeAssessment', 'CLOSED', 'Closed']])('updates lifecycle from %s without a second retrieval', async (status, button, method, next, label) => {
    await open(status); api[method].mockResolvedValue({ ...draft, status: next }); click(button);
    await screen.findByText(label, { exact: true });
    expect(api[method]).toHaveBeenCalledWith(9);
    expect(api.getAssessment).toHaveBeenCalledTimes(1);
    click('Back to assessments'); expect(screen.getByText(label, { exact: true })).toBeInTheDocument();
});
test('preserves draft when publication fails', async () => {
    await open(); api.publishAssessment.mockRejectedValue(new Error('Incomplete question.')); click('Publish assessment');
    expect(await screen.findByRole('alert')).toHaveTextContent('Incomplete question.');
    expect(screen.getByRole('button', { name: 'Publish assessment' })).toBeEnabled();
});
test('updates question metadata without losing its options', async () => {
    await open(); api.updateQuestion.mockResolvedValue({ ...question, questionText: 'Updated question?', points: 20, options: undefined });
    click('Edit question'); expect(screen.queryByLabelText('Question display order')).not.toBeInTheDocument(); change('Edit question text', 'Updated question?'); change('Edit question points', '20'); click('Save question');
    await screen.findByRole('heading', { name: 'Updated question?' });
    expect(api.updateQuestion).toHaveBeenCalledWith(11, { questionText: 'Updated question?', points: 20, displayOrder: 1 });
    expect(screen.getByText('First answer')).toBeInTheDocument();
});
test('deletes a question', async () => {
    await open(); api.deleteQuestion.mockResolvedValue(undefined); click('Delete question');
    await screen.findByText('No questions added yet.'); expect(api.deleteQuestion).toHaveBeenCalledWith(11);
});
test('adds an option to an existing question', async () => {
    await open(); api.addOption.mockResolvedValue({ id: 22, questionId: 11, optionText: 'Second answer', correct: false, displayOrder: 2 });
    click('Add option'); expect(screen.queryByLabelText('Option display order')).not.toBeInTheDocument(); change('Answer text', 'Second answer'); click('Save option');
    await screen.findByText('Second answer'); expect(api.addOption).toHaveBeenCalledWith(11, { optionText: 'Second answer', correct: false, displayOrder: 2 });
});
test('edits an option', async () => {
    await open(); api.updateOption.mockResolvedValue({ ...option, optionText: 'Revised answer' });
    click('Edit option'); expect(screen.queryByLabelText('Option display order')).not.toBeInTheDocument(); change('Answer text', 'Revised answer'); click('Save option');
    await screen.findByText('Revised answer'); expect(api.updateOption).toHaveBeenCalledWith(21, { optionText: 'Revised answer', correct: true, displayOrder: 1 });
});
test('deletes an option', async () => {
    await open(); api.deleteOption.mockResolvedValue(undefined); click('Delete option');
    await waitFor(() => expect(screen.queryByText('First answer')).not.toBeInTheDocument());
    expect(api.deleteOption).toHaveBeenCalledWith(21);
});
test('keeps an option editor open on error', async () => {
    await open(); api.updateOption.mockRejectedValue(new Error('Option failed.')); click('Edit option'); change('Answer text', 'Retry answer'); click('Save option');
    expect(await screen.findByRole('alert')).toHaveTextContent('Option failed.'); expect(screen.getByLabelText('Answer text')).toHaveValue('Retry answer');
});
test('keeps a partially created question and allows repair rather than duplicate creation', async () => {
    await open(); api.addQuestion.mockResolvedValue({ id: 12, questionText: 'New question?', points: 10, displayOrder: 2 });
    api.addOption.mockResolvedValueOnce({ id: 31, optionText: 'A', correct: true, displayOrder: 1 }).mockRejectedValueOnce(new Error('Option failed.'));
    change('Question text', 'New question?');['A', 'B', 'C', 'D'].forEach((value, i) => change(`Option ${i + 1}`, value)); click('Add question');
    expect(await screen.findByRole('alert')).toHaveTextContent('Question created, but not all options were saved.');
    expect(screen.getByRole('heading', { name: 'New question?' })).toBeInTheDocument();
    expect(screen.getByLabelText('Question text')).toHaveValue(''); expect(api.addQuestion).toHaveBeenCalledTimes(1);
});
test('adds a question with all four options', async () => {
    await open(); api.addQuestion.mockResolvedValue({ id: 12, questionText: 'New question?', points: 10, displayOrder: 2 });
    api.addOption.mockImplementation(async (id, data) => ({ id: 30 + data.displayOrder, questionId: id, ...data }));
    change('Question text', 'New question?');['A', 'B', 'C', 'D'].forEach((value, i) => change(`Option ${i + 1}`, value));
    fireEvent.click(screen.getByRole('radio', { name: 'Option 2 is correct' })); click('Add question');
    await screen.findByText('Question added successfully.');
    expect(api.addQuestion).toHaveBeenCalledWith(9, { questionText: 'New question?', points: 10, displayOrder: 2 });
    expect(api.addOption).toHaveBeenCalledTimes(4);
    expect(api.addOption).toHaveBeenCalledWith(12, { optionText: 'B', correct: true, displayOrder: 2 });
    expect(screen.getByText('D')).toBeInTheDocument();
});
test('does not reset question inputs after creation fails', async () => {
    await open(); api.addQuestion.mockRejectedValue(new Error('Question failed.'));
    change('Question text', 'Retry question?');['A', 'B', 'C', 'D'].forEach((value, i) => change(`Option ${i + 1}`, value)); click('Add question');
    expect(await screen.findByRole('alert')).toHaveTextContent('Question failed.');
    expect(screen.getByLabelText('Question text')).toHaveValue('Retry question?'); expect(api.addOption).not.toHaveBeenCalled();
});
test('disables mutation and navigation controls during publication', async () => {
    await open(); let resolve; api.publishAssessment.mockReturnValue(new Promise(r => { resolve = r; }));
    click('Publish assessment');
    for (const name of ['Publish assessment', 'Delete assessment', 'Edit question', 'Back to assessments']) expect(screen.getByRole('button', { name })).toBeDisabled();
    await act(async () => resolve({ ...draft, status: 'PUBLISHED' }));
    expect(screen.getByRole('button', { name: 'Close assessment' })).toBeEnabled();
});
test.each(["PUBLISHED", "CLOSED"])(
    "renders %s assessment details without duplicate React keys",
    async status => {
        const consoleError = jest
            .spyOn(console, "error")
            .mockImplementation(() => { });

        try {
            await open(status);

            expect(
                screen.getByRole("heading", {
                    name: "Learner results"
                })
            ).toBeInTheDocument();

            expect(
                screen.getByRole("heading", {
                    name: "Assessment questions"
                })
            ).toBeInTheDocument();

            const duplicateKeyWarnings =
                consoleError.mock.calls.filter(args =>
                    args.some(arg =>
                        String(arg).includes(
                            "same key"
                        )
                    )
                );

            expect(duplicateKeyWarnings).toHaveLength(0);
        } finally {
            consoleError.mockRestore();
        }
    }
);

test('rejects a second correct answer when saving a new option', async () => {
    await open(); click('Add option'); change('Answer text', 'Second answer');
    fireEvent.click(screen.getByRole('checkbox', { name: 'Correct answer' }));
    click('Save option');
    expect(screen.getByRole('alert')).toHaveTextContent('A question can have only one correct answer. Unmark the existing correct answer first.');
    expect(api.addOption).not.toHaveBeenCalled();
    expect(api.publishAssessment).not.toHaveBeenCalled();
    expect(screen.getByLabelText('Answer text')).toHaveValue('Second answer');
    api.addOption.mockResolvedValue({ id: 22, questionId: 11, optionText: 'Second answer', correct: false, displayOrder: 2 });
    fireEvent.click(screen.getByRole('checkbox', { name: 'Correct answer' }));
    click('Save option'); await screen.findByText('Second answer');
    expect(api.addOption).toHaveBeenCalledWith(11, { optionText: 'Second answer', correct: false, displayOrder: 2 });
});

 test('uses accessible icon-only edit and delete option controls', async () => {
    await open();
    for (const name of ['Edit option', 'Delete option']) {
        const button = screen.getByRole('button', { name });
        expect(button).toHaveAttribute('title', name);
        expect(button.textContent.trim()).toBe('');
        expect(button.querySelector('svg')).toHaveAttribute('aria-hidden', 'true');
    }
    click('Edit option');
    expect(screen.getByLabelText('Answer text')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Delete option' })).toBeDisabled();
});
