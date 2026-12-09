import { act, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import ReviewModerationPage from "../pages/ReviewModerationPage.jsx";

const queue = [
    { id: 1, courseId: 1, learnerId: 7, rating: 5, content: "Loved it", createdAt: "2026-12-01T10:00:00Z" },
    { id: 2, courseId: 2, learnerId: 8, rating: 2, content: "Too fast", createdAt: "2026-12-02T10:00:00Z" },
];

function renderPage(props = {}) {
    render(
        <MemoryRouter>
            <ReviewModerationPage loadQueue={() => Promise.resolve(queue)} moderate={jest.fn(() => Promise.resolve({}))} {...props} />
        </MemoryRouter>,
    );
}

test("shows a loading state, then the waiting reviews", async () => {
    renderPage();
    expect(screen.getByText("Loading reviews...")).toBeInTheDocument();
    const list = await screen.findByRole("list", { name: "Reviews waiting for moderation" });
    expect(within(list).getAllByRole("listitem")).toHaveLength(2);
});

test("shows an empty message when nothing is waiting", async () => {
    renderPage({ loadQueue: () => Promise.resolve([]) });
    expect(await screen.findByText("No reviews waiting for moderation.")).toBeInTheDocument();
});

test("shows an error when the queue fails to load", async () => {
    renderPage({ loadQueue: () => Promise.reject(new Error("boom")) });
    expect(await screen.findByText("Unable to load the moderation queue.")).toBeInTheDocument();
});

test("publishing removes the review and confirms", async () => {
    const moderate = jest.fn(() => Promise.resolve({}));
    renderPage({ moderate });
    const item = await screen.findByRole("listitem", { name: "Review 1" });

    await userEvent.click(within(item).getByRole("button", { name: "Publish" }));

    expect(moderate).toHaveBeenCalledWith(1, "PUBLISHED");
    expect(await screen.findByText("Review published.")).toBeInTheDocument();
    expect(screen.queryByRole("listitem", { name: "Review 1" })).not.toBeInTheDocument();
    expect(screen.getByRole("listitem", { name: "Review 2" })).toBeInTheDocument();
});

test("hiding removes the review and confirms", async () => {
    const moderate = jest.fn(() => Promise.resolve({}));
    renderPage({ moderate });
    const item = await screen.findByRole("listitem", { name: "Review 2" });

    await userEvent.click(within(item).getByRole("button", { name: "Hide" }));

    expect(moderate).toHaveBeenCalledWith(2, "HIDDEN");
    expect(await screen.findByText("Review hidden.")).toBeInTheDocument();
});

test("a failed update keeps the review and shows an error", async () => {
    renderPage({ moderate: () => Promise.reject(new Error("nope")) });
    const item = await screen.findByRole("listitem", { name: "Review 1" });

    await userEvent.click(within(item).getByRole("button", { name: "Publish" }));

    expect(await screen.findByText("Could not update the review. Please try again.")).toBeInTheDocument();
    expect(screen.getByRole("listitem", { name: "Review 1" })).toBeInTheDocument();
});

test("falls back to an empty list when the API returns something unexpected", async () => {
    renderPage({ loadQueue: () => Promise.resolve(null) });
    expect(await screen.findByText("No reviews waiting for moderation.")).toBeInTheDocument();
});

test("disables every review's buttons while one update is pending", async () => {
    let finish;
    const moderate = jest.fn(() => new Promise((resolve) => { finish = resolve; }));
    renderPage({ moderate });
    const first = await screen.findByRole("listitem", { name: "Review 1" });
    const second = screen.getByRole("listitem", { name: "Review 2" });

    await userEvent.click(within(first).getByRole("button", { name: "Publish" }));

    expect(within(second).getByRole("button", { name: "Publish" })).toBeDisabled();
    expect(within(second).getByRole("button", { name: "Hide" })).toBeDisabled();
    await userEvent.click(within(second).getByRole("button", { name: "Hide" }));
    expect(moderate).toHaveBeenCalledTimes(1);

    await act(async () => finish({}));
    expect(await screen.findByText("Review published.")).toBeInTheDocument();
    expect(within(screen.getByRole("listitem", { name: "Review 2" })).getByRole("button", { name: "Hide" })).toBeEnabled();
});
