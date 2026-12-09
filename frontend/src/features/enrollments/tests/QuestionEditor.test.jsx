import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import QuestionEditor from "../components/organisms/QuestionEditor.jsx";

const click = name => fireEvent.click(screen.getByRole("button", { name, exact: true }));
const field = n => screen.getByRole("textbox", { name: `Option ${n}`, exact: true });
const change = (el, value) => fireEvent.change(el, { target: { value } });
const correct = n => screen.getByRole("radio", { name: `Option ${n} is correct` });
const submit = () => screen.getByRole("button", { name: "Add question" });

test("adds option fields without losing existing answers or selection", () => {
    const onSave = jest.fn();
    render(<QuestionEditor onSave={onSave} busy={false} />);
    change(field(2), "B");
    fireEvent.click(correct(2));
    click("Add option field");
    expect(field(5)).toHaveValue("");
    expect(field(2)).toHaveValue("B");
    expect(correct(2)).toBeChecked();
    expect(onSave).not.toHaveBeenCalled();
});

test("removes fields down to two and disables removal at the minimum", () => {
    render(<QuestionEditor onSave={jest.fn()} busy={false} />);
    click("Remove option 4");
    click("Remove option 3");
    expect(screen.getAllByRole("radio")).toHaveLength(2);
    expect(screen.getByRole("button", { name: "Remove option 1" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Remove option 2" })).toBeDisabled();
    click("Remove option 1");
    expect(screen.getAllByRole("radio")).toHaveLength(2);
    click("Add option field");
    expect(screen.getByRole("button", { name: "Remove option 1" })).toBeEnabled();
});

test("keeps the correct answer selected when an earlier field is removed and submits contiguous order", async () => {
    const onSave = jest.fn().mockResolvedValue(true);
    render(<QuestionEditor onSave={onSave} busy={false} />);
    change(screen.getByLabelText("Question text"), "Question?");
    change(field(2), "B"); change(field(3), "C");
    fireEvent.click(correct(3));
    click("Remove option 1"); click("Remove option 3");
    expect(field(1)).toHaveValue("B");
    expect(correct(2)).toBeChecked();
    fireEvent.click(submit());
    expect(onSave).toHaveBeenCalledWith({ questionText: "Question?", points: 10, options: [
        { optionText: "B", correct: false, displayOrder: 1 },
        { optionText: "C", correct: true, displayOrder: 2 }
    ] });
    await waitFor(() => expect(field(4)).toHaveValue(""));
    expect(correct(1)).toBeChecked();
});

test("requires an explicit new correct answer when the selected field is removed", () => {
    render(<QuestionEditor onSave={jest.fn()} busy={false} />);
    change(screen.getByLabelText("Question text"), "Question?");
    change(field(2), "B"); change(field(3), "C");
    click("Remove option 1"); click("Remove option 3");
    expect(screen.getByRole("status")).toHaveTextContent("Select a correct answer before saving.");
    expect(submit()).toBeDisabled();
    fireEvent.click(correct(2));
    expect(submit()).toBeEnabled();
});

test("disables dynamic controls while saving", () => {
    render(<QuestionEditor onSave={jest.fn()} busy />);
    expect(screen.getByRole("button", { name: "Add option field" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Remove option 1" })).toBeDisabled();
});

test("preserves added fields when saving fails", async () => {
    const onSave = jest.fn().mockResolvedValue(false);
    render(<QuestionEditor onSave={onSave} busy={false} />);
    click("Add option field");
    change(screen.getByLabelText("Question text"), "Question?");
    for (let n = 1; n <= 5; n++) change(field(n), `Answer ${n}`);
    fireEvent.click(submit());
    await waitFor(() => expect(onSave).toHaveBeenCalledTimes(1));
    expect(field(5)).toHaveValue("Answer 5");
});


test("rejects direct form submission when invalid or busy", () => {
    const save = jest.fn();
    const { rerender } = render(<QuestionEditor onSave={save} busy={false} />);
    fireEvent.submit(submit().closest("form"));
    expect(save).not.toHaveBeenCalled();
    change(screen.getByLabelText("Question text"), "Question?");
    for (let n = 1; n <= 4; n++) change(field(n), `Answer ${n}`);
    rerender(<QuestionEditor onSave={save} busy />);
    fireEvent.submit(screen.getByRole("button", { name: "Saving..." }).closest("form"));
    expect(save).not.toHaveBeenCalled();
});
test.each(["0", "1.5", "2147483648"])("rejects invalid point value %s", points => {
    const save = jest.fn();
    render(<QuestionEditor onSave={save} busy={false} />);
    change(screen.getByLabelText("Question text"), "Question?");
    for (let n = 1; n <= 4; n++) change(field(n), `Answer ${n}`);
    change(screen.getByLabelText("Points"), points);
    expect(submit()).toBeDisabled();
    expect(save).not.toHaveBeenCalled();
});
