import { act, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import CourseDetailsPage from "../pages/CourseDetailsPage.jsx";

// Jest supplies test/expect/jest; Testing Library renders React into a test DOM.

// Recovered from the uploaded page file; isolated data, not an approved API DTO.
const course = {
    id: 101,
    title: "Java Basics",
    description: "Learn Java fundamentals.",
};

test("loads the selected course and displays its title and description", async () => {
    // Arrange a predictable response, render the page, then await its visible result.
    const loadCourse = jest.fn().mockResolvedValue(course);
    render(<CourseDetailsPage courseId={101} loadCourse={loadCourse} />);
    expect(
        await screen.findByRole("heading", { level: 1, name: "Java Basics" }),
    ).toBeInTheDocument();
    expect(screen.getByText("Learn Java fundamentals.")).toBeInTheDocument();
    expect(loadCourse).toHaveBeenCalledWith(101);
    expect(screen.queryByRole("status")).not.toBeInTheDocument();
});

// Step 22: replaces the old TODO. Objectives keep the API order; prerequisites list titles.
test("shows the selected course objectives and prerequisites", async () => {
    const loadCourse = jest.fn().mockResolvedValue({
        ...course,
        objectives: [
            { id: 1, position: 1, text: "Write a class" },
            { id: 2, position: 2, text: "Use a loop" },
        ],
        prerequisites: [{ id: 50, title: "Programming 101" }],
    });
    render(<CourseDetailsPage courseId={101} loadCourse={loadCourse} />);
    const objectives = await screen.findByRole("region", { name: "Objectives" });
    expect(within(objectives).getAllByRole("listitem").map((item) => item.textContent))
        .toEqual(["Write a class", "Use a loop"]);
    const prerequisites = screen.getByRole("region", { name: "Prerequisites" });
    expect(within(prerequisites).getByText("Programming 101")).toBeInTheDocument();
});

test("hides the objectives and prerequisites sections when a course has none", async () => {
    render(
        <CourseDetailsPage
            courseId={101}
            loadCourse={jest.fn().mockResolvedValue({ ...course, objectives: [], prerequisites: [] })}
        />,
    );
    await screen.findByRole("heading", { level: 1, name: "Java Basics" });
    expect(screen.queryByRole("region", { name: "Objectives" })).not.toBeInTheDocument();
    expect(screen.queryByRole("region", { name: "Prerequisites" })).not.toBeInTheDocument();
});

test("shows loading while the selected course request is pending", () => {
    const loadCourse = jest.fn(() => new Promise(() => {}));
    render(<CourseDetailsPage courseId={101} loadCourse={loadCourse} />);
    expect(screen.getByRole("status")).toHaveTextContent("Loading course...");
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
});

test("reports a failure and retries the same course without fallback data", async () => {
    // First reject, then resolve: the test verifies both the error view and recovery.
    const loadCourse = jest.fn()
        .mockRejectedValueOnce(new Error("Network unavailable"))
        .mockResolvedValueOnce(course);
    render(<CourseDetailsPage courseId={101} loadCourse={loadCourse} />);
    expect(await screen.findByRole("alert")).toHaveTextContent(
        "Unable to load course. Please try again.",
    );
    expect(screen.queryByText("Java Basics")).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(
        await screen.findByRole("heading", { name: "Java Basics" }),
    ).toBeInTheDocument();
    expect(loadCourse.mock.calls).toEqual([[101], [101]]);
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Retry" })).not.toBeInTheDocument();
});

test.each([null, [], {}, { title: "Invalid", description: {} }])(
    "treats an invalid loader result as failure: %p",
    async (result) => {
        // Each table entry runs as its own test of malformed response handling.
        render(
            <CourseDetailsPage
                courseId={101}
                loadCourse={jest.fn().mockResolvedValue(result)}
            />,
        );
        expect(await screen.findByRole("alert")).toHaveTextContent(
            "Unable to load course. Please try again.",
        );
    },
);

test("ignores an older response after the selected course changes", async () => {
    // Resolve the first request last to simulate out-of-order network responses.
    let resolveOldRequest;
    const oldResult = new Promise((resolve) => {
        resolveOldRequest = resolve;
    });
    const loadCourse = jest.fn()
        .mockReturnValueOnce(oldResult)
        .mockResolvedValueOnce({
            id: 102,
            title: "React Basics",
            description: "Current course.",
        });
    const { rerender } = render(
        <CourseDetailsPage courseId={101} loadCourse={loadCourse} />,
    );
    await waitFor(() => expect(loadCourse).toHaveBeenCalledWith(101));
    rerender(<CourseDetailsPage courseId={102} loadCourse={loadCourse} />);
    expect(await screen.findByText("Current course.")).toBeInTheDocument();
    // act lets React process the manually resolved promise before assertions run.
    await act(async () => resolveOldRequest(course));
    expect(screen.getByText("Current course.")).toBeInTheDocument();
    expect(screen.queryByText("Java Basics")).not.toBeInTheDocument();
    expect(loadCourse).toHaveBeenLastCalledWith(102);
});

test("the default HTTP API requires a session instead of inventing a course", async () => {
    // Without a saved session the shared client sends no token; the server answers 401.
    const originalFetch = globalThis.fetch;
    globalThis.fetch = jest.fn().mockResolvedValue({
        ok: false,
        status: 401,
        json: () => Promise.resolve({ code: "UNAUTHORIZED" }),
    });
    try {
        render(<CourseDetailsPage courseId={101} />);
        expect(await screen.findByRole("alert")).toHaveTextContent(
            "Please sign in to view this course.",
        );
        expect(screen.queryByText("Java Basics")).not.toBeInTheDocument();
        expect(globalThis.fetch.mock.calls[0][1].headers.Authorization).toBeUndefined();
    } finally {
        globalThis.fetch = originalFetch;
    }
});

test("handles a loader that throws before returning a promise", async () => {
    render(
        <CourseDetailsPage
            courseId={101}
            loadCourse={() => { throw new Error("Loader failed"); }}
        />,
    );
    expect(await screen.findByRole("alert")).toHaveTextContent(
        "Unable to load course. Please try again.",
    );
});

test("does not display a different course returned for the selected ID", async () => {
    render(
        <CourseDetailsPage
            courseId={101}
            loadCourse={jest.fn().mockResolvedValue({ ...course, id: 102 })}
        />,
    );
    expect(await screen.findByRole("alert")).toBeInTheDocument();
    expect(screen.queryByText("Java Basics")).not.toBeInTheDocument();
});

// Match the documented HTTP meanings and the team's numeric error.status convention.
test.each([
    [401, "Please sign in to view this course."],
    [403, "You do not have permission to view this course."],
    [404, "Course not found."],
])("shows a safe message without Retry for status %s", async (status, message) => {
    const error = Object.assign(new Error("Private server details"), { status });
    render(
        <CourseDetailsPage
            courseId={101}
            loadCourse={jest.fn().mockRejectedValue(error)}
        />,
    );
    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    expect(screen.queryByRole("button", { name: "Retry" })).not.toBeInTheDocument();
    expect(screen.queryByText("Private server details")).not.toBeInTheDocument();
    expect(screen.queryByText("Java Basics")).not.toBeInTheDocument();
});

test.each([500, 503])("allows retry after a temporary server error %s", async (status) => {
    const loadCourse = jest.fn()
        .mockRejectedValueOnce(Object.assign(new Error("Server failed"), { status }))
        .mockResolvedValueOnce(course);
    render(<CourseDetailsPage courseId={101} loadCourse={loadCourse} />);
    expect(await screen.findByRole("alert")).toHaveTextContent(
        "Unable to load course. Please try again.",
    );
    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(
        await screen.findByRole("heading", { name: "Java Basics" }),
    ).toBeInTheDocument();
    expect(loadCourse.mock.calls).toEqual([[101], [101]]);
});

test("clears previous details when the next course request is forbidden", async () => {
    const loadCourse = jest.fn()
        .mockResolvedValueOnce(course)
        .mockRejectedValueOnce(Object.assign(new Error("Denied"), { status: 403 }));
    const { rerender } = render(
        <CourseDetailsPage courseId={101} loadCourse={loadCourse} />,
    );
    expect(
        await screen.findByRole("heading", { name: "Java Basics" }),
    ).toBeInTheDocument();
    rerender(<CourseDetailsPage courseId={102} loadCourse={loadCourse} />);
    expect(await screen.findByRole("alert")).toHaveTextContent(
        "You do not have permission to view this course.",
    );
    expect(screen.queryByText("Java Basics")).not.toBeInTheDocument();
    expect(screen.queryByText("Learn Java fundamentals.")).not.toBeInTheDocument();
});

test("ignores an obsolete forbidden response after the current course loads", async () => {
    // Permission errors from an old request must not replace the new course's state.
    let rejectOldRequest;
    const oldRequest = new Promise((resolve, reject) => { rejectOldRequest = reject; });
    const loadCourse = jest.fn()
        .mockReturnValueOnce(oldRequest)
        .mockResolvedValueOnce({ ...course, id: 102, title: "React Basics" });
    const { rerender } = render(
        <CourseDetailsPage courseId={101} loadCourse={loadCourse} />,
    );
    rerender(<CourseDetailsPage courseId={102} loadCourse={loadCourse} />);
    expect(
        await screen.findByRole("heading", { name: "React Basics" }),
    ).toBeInTheDocument();
    await act(async () => {
        rejectOldRequest(Object.assign(new Error("Old denial"), { status: 403 }));
    });
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "React Basics" })).toBeInTheDocument();
});
