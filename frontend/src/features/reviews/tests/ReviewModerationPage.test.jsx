import { act, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import ReviewModerationPage from "../pages/ReviewModerationPage.jsx";

const javaCourse = "c0ffee00-1111-4222-8333-444455556666";
const sqlCourse = "5e1ec700-1111-4222-8333-444455556666";

const visible = {
    id: "r1", courseId: javaCourse, learnerId: "7e57e570-aaaa-4bbb-8ccc-dddddddddddd",
    rating: 5, comment: "Loved it", moderationStatus: "VISIBLE", createdAt: "2026-12-02T10:00:00Z",
};
const hidden = {
    id: "r2", courseId: sqlCourse, learnerId: "8e57e570-aaaa-4bbb-8ccc-dddddddddddd",
    rating: 1, comment: "Spam link", moderationStatus: "HIDDEN", createdAt: "2026-12-01T10:00:00Z",
};

function page(content, { number = 0, totalPages = 1 } = {}) {
    return { content, page: number, size: 10, totalElements: content.length, totalPages };
}

const titles = { [javaCourse]: "Java Basics", [sqlCourse]: "SQL Joins" };

function renderPage(props = {}) {
    const handlers = {
        loadReviews: jest.fn(() => Promise.resolve(page([visible, hidden]))),
        loadCourseTitle: jest.fn((id) => Promise.resolve(titles[id] ?? null)),
        moderate: jest.fn((id, status) => Promise.resolve({ id, moderationStatus: status })),
        ...props,
    };
    render(
        <MemoryRouter>
            <ReviewModerationPage {...handlers} />
        </MemoryRouter>,
    );
    return handlers;
}

function item(courseTitle) {
    return screen.findByRole("listitem", { name: `Review of ${courseTitle}` });
}

test("loads every review, newest first, and names each course", async () => {
    const { loadReviews, loadCourseTitle } = renderPage();
    expect(screen.getByText("Loading reviews...")).toBeInTheDocument();

    const list = await screen.findByRole("list", { name: "Reviews to moderate" });
    expect(within(list).getAllByRole("listitem")).toHaveLength(2);
    expect(await item("Java Basics")).toBeInTheDocument();
    expect(await item("SQL Joins")).toBeInTheDocument();
    expect(loadReviews).toHaveBeenCalledWith({ status: "", page: 0 });
    expect(loadCourseTitle).toHaveBeenCalledTimes(2);
});

test("asks for each course title only once", async () => {
    const { loadCourseTitle } = renderPage({
        loadReviews: () => Promise.resolve(page([visible, { ...visible, id: "r3" }])),
    });

    expect(await screen.findAllByRole("listitem", { name: "Review of Java Basics" })).toHaveLength(2);
    expect(loadCourseTitle).toHaveBeenCalledTimes(1);
});

test("filters by status", async () => {
    const user = userEvent.setup();
    const loadReviews = jest.fn(({ status }) =>
        Promise.resolve(page([visible, hidden].filter((r) => !status || r.moderationStatus === status))));
    renderPage({ loadReviews });

    await user.click(await screen.findByRole("button", { name: "Hidden" }));

    expect(loadReviews).toHaveBeenLastCalledWith({ status: "HIDDEN", page: 0 });
    expect(screen.getByRole("button", { name: "Hidden" })).toHaveAttribute("aria-pressed", "true");
    expect(await item("SQL Joins")).toBeInTheDocument();
    expect(screen.queryByRole("listitem", { name: "Review of Java Basics" })).not.toBeInTheDocument();
});

test("shows an empty message for the chosen filter", async () => {
    const user = userEvent.setup();
    renderPage({ loadReviews: () => Promise.resolve(page([], { totalPages: 0 })) });

    expect(await screen.findByText("No reviews yet.")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Hidden" }));
    expect(await screen.findByText("No hidden reviews.")).toBeInTheDocument();
});

test("shows an error when the reviews fail to load", async () => {
    renderPage({ loadReviews: () => Promise.reject(new Error("boom")) });
    expect(await screen.findByText("Unable to load reviews for moderation.")).toBeInTheDocument();
});

test("hiding a review updates its status in place and confirms", async () => {
    const user = userEvent.setup();
    const { moderate } = renderPage();
    const java = await item("Java Basics");

    await user.click(within(java).getByRole("button", { name: "Hide" }));

    expect(moderate).toHaveBeenCalledWith("r1", "HIDDEN");
    expect(await screen.findByRole("status")).toHaveTextContent("Review hidden.");
    expect(within(java).getByText("Hidden")).toBeInTheDocument();
    expect(within(java).getByRole("button", { name: "Show again" })).toBeInTheDocument();
});

test("showing a hidden review again removes it from the Hidden filter", async () => {
    const user = userEvent.setup();
    const { moderate } = renderPage({
        loadReviews: jest.fn(({ status }) => Promise.resolve(page(status === "HIDDEN" ? [hidden] : [visible, hidden]))),
    });

    await user.click(await screen.findByRole("button", { name: "Hidden" }));
    const sql = await item("SQL Joins");
    await user.click(within(sql).getByRole("button", { name: "Show again" }));

    expect(moderate).toHaveBeenCalledWith("r2", "VISIBLE");
    expect(await screen.findByText("Review is visible again.")).toBeInTheDocument();
    expect(screen.queryByRole("listitem", { name: "Review of SQL Joins" })).not.toBeInTheDocument();
    expect(screen.getByText("No hidden reviews.")).toBeInTheDocument();
});

test("a failed update keeps the review as it was and shows an error", async () => {
    const user = userEvent.setup();
    renderPage({ moderate: () => Promise.reject(new Error("nope")) });
    const java = await item("Java Basics");

    await user.click(within(java).getByRole("button", { name: "Hide" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Could not update the review");
    expect(within(java).getByText("Visible")).toBeInTheDocument();
});

test("disables every review's button while one update is pending", async () => {
    const user = userEvent.setup();
    let finish;
    renderPage({ moderate: () => new Promise((resolve) => { finish = resolve; }) });
    const java = await item("Java Basics");
    const sql = await item("SQL Joins");

    await user.click(within(java).getByRole("button", { name: "Hide" }));
    expect(within(sql).getByRole("button", { name: "Show again" })).toBeDisabled();

    await act(async () => finish({ moderationStatus: "HIDDEN" }));
    expect(within(sql).getByRole("button", { name: "Show again" })).toBeEnabled();
});

test("loads more reviews on request", async () => {
    const user = userEvent.setup();
    const loadReviews = jest.fn()
        .mockResolvedValueOnce(page([visible], { totalPages: 2 }))
        .mockResolvedValueOnce(page([hidden], { number: 1, totalPages: 2 }));
    renderPage({ loadReviews });

    await user.click(await screen.findByRole("button", { name: "Show more reviews" }));

    expect(await item("SQL Joins")).toBeInTheDocument();
    expect(loadReviews).toHaveBeenLastCalledWith({ status: "", page: 1 });
    expect(screen.queryByRole("button", { name: "Show more reviews" })).not.toBeInTheDocument();
});

test("keeps the list when loading more fails", async () => {
    const user = userEvent.setup();
    const loadReviews = jest.fn()
        .mockResolvedValueOnce(page([visible], { totalPages: 2 }))
        .mockRejectedValueOnce(new Error("down"));
    renderPage({ loadReviews });

    await user.click(await screen.findByRole("button", { name: "Show more reviews" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Could not load more reviews");
    expect(await item("Java Basics")).toBeInTheDocument();
});

test("still lists a review when its course title cannot be loaded", async () => {
    renderPage({ loadCourseTitle: () => Promise.reject(new Error("course-service down")) });

    expect(await screen.findByRole("listitem", { name: "Review of course c0ffee00" })).toBeInTheDocument();
});
