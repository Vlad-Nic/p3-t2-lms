import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import AssistantPage from "../pages/AssistantPage.jsx";

const answer = {
    answer: "A programming language.",
    sources: [
        { document: "java.pdf", chunkId: "c1", page: 4, section: "Basics" },
        { document: "java.pdf", chunkId: "c2", page: 4, section: "Basics" },
        { document: "guide.md", chunkId: "c3", page: null, section: null },
    ],
    grounded: true,
    sessionId: "s1",
};

const input = () => screen.getByLabelText("Your question");

function askFor(text) {
    fireEvent.change(input(), { target: { value: text } });
    fireEvent.click(screen.getByRole("button", { name: "Ask" }));
}

test("shows the question, the answer and each source once", async () => {
    const ask = jest.fn().mockResolvedValue(answer);
    render(<AssistantPage ask={ask} />);

    askFor("  What is Java?  ");

    expect(await screen.findByText("A programming language.")).toBeInTheDocument();
    expect(screen.getByText("What is Java?")).toBeInTheDocument();
    expect(ask).toHaveBeenCalledWith({ question: "What is Java?", sessionId: null });
    const sources = within(screen.getByRole("list", { name: "Sources" })).getAllByRole("listitem");
    expect(sources.map((item) => item.textContent)).toEqual(["java.pdf, page 4, Basics", "guide.md"]);
    expect(screen.queryByText(/not confirmed/)).not.toBeInTheDocument();
    expect(input()).toHaveValue("");
});

test("warns when the answer is not grounded", async () => {
    render(<AssistantPage ask={jest.fn().mockResolvedValue({ ...answer, sources: [], grounded: false })} />);

    askFor("What is Java?");

    expect(await screen.findByText(/not confirmed by an approved document/)).toBeInTheDocument();
    expect(screen.queryByRole("list", { name: "Sources" })).not.toBeInTheDocument();
});

test("a follow-up keeps the session and a new conversation drops it", async () => {
    const ask = jest.fn().mockResolvedValue(answer);
    render(<AssistantPage ask={ask} />);

    askFor("First question");
    await screen.findByText("A programming language.");
    askFor("Second question");
    await waitFor(() => expect(screen.getAllByText("A programming language.")).toHaveLength(2));
    expect(ask).toHaveBeenLastCalledWith({ question: "Second question", sessionId: "s1" });

    fireEvent.click(screen.getByRole("button", { name: "New conversation" }));
    expect(screen.queryByText("First question")).not.toBeInTheDocument();
    askFor("Third question");
    await screen.findByText("A programming language.");
    expect(ask).toHaveBeenLastCalledWith({ question: "Third question", sessionId: null });
});

test("shows progress and blocks a second question while waiting", () => {
    const ask = jest.fn(() => new Promise(() => {}));
    render(<AssistantPage ask={ask} />);

    askFor("What is Java?");

    expect(screen.getByRole("status")).toHaveTextContent("Looking for an answer...");
    expect(screen.getByRole("button", { name: "Asking..." })).toBeDisabled();
    fireEvent.change(input(), { target: { value: "Another one" } });
    fireEvent.keyDown(input(), { key: "Enter" });
    expect(ask).toHaveBeenCalledTimes(1);
});

test("Enter sends and Shift+Enter does not", async () => {
    const ask = jest.fn().mockResolvedValue(answer);
    render(<AssistantPage ask={ask} />);
    fireEvent.change(input(), { target: { value: "What is Java?" } });

    fireEvent.keyDown(input(), { key: "Enter", shiftKey: true });
    expect(ask).not.toHaveBeenCalled();

    fireEvent.keyDown(input(), { key: "Enter" });
    expect(await screen.findByText("A programming language.")).toBeInTheDocument();
});

test("refuses a question that is too short", () => {
    const ask = jest.fn();
    render(<AssistantPage ask={ask} />);

    askFor("  a ");

    expect(screen.getByRole("alert")).toHaveTextContent("Please enter at least 3 characters.");
    expect(screen.queryByRole("button", { name: "Try again" })).not.toBeInTheDocument();
    expect(ask).not.toHaveBeenCalled();
});

test("Try again resends the question without repeating it on screen", async () => {
    const ask = jest
        .fn()
        .mockRejectedValueOnce(Object.assign(new Error("down"), { status: 503 }))
        .mockResolvedValueOnce(answer);
    render(<AssistantPage ask={ask} />);
    askFor("What is Java?");

    fireEvent.click(await screen.findByRole("button", { name: "Try again" }));

    expect(await screen.findByText("A programming language.")).toBeInTheDocument();
    expect(ask).toHaveBeenLastCalledWith({ question: "What is Java?", sessionId: null });
    expect(screen.getAllByText("What is Java?")).toHaveLength(1);
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
});

test.each([
    [400, "Please rephrase it"],
    [401, "Please sign in again"],
    [403, "You do not have access"],
    [429, "Too many questions"],
    [503, "not available right now"],
    [504, "took too long"],
    [undefined, "Unable to get an answer"],
])("shows a friendly message for %s", async (status, message) => {
    render(<AssistantPage ask={jest.fn().mockRejectedValue(Object.assign(new Error("x"), { status }))} />);

    askFor("What is Java?");

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
});
