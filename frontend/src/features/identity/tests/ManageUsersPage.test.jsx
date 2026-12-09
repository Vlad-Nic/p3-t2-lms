import { render, screen, fireEvent, waitFor, within } from "@testing-library/react";
import { AuthProvider } from "../auth/AuthContext.jsx";
import ManageUsersPage, { messageFor } from "../pages/ManageUsersPage.jsx";
import { saveSession, clearSession } from "../services/session.js";
import { ApiError } from "../../../services/apiError.js";

const ME = { id: 1, firstName: "Alice", lastName: "Admin", email: "admin1@lms.dev", roles: ["ADMIN"], active: true };
const TINA = { id: 3, firstName: "Tina", lastName: "Turner", email: "trainer1@lms.dev", roles: ["TRAINER"], active: true };
const IVAN = { id: 15, firstName: "Ivan", lastName: "Inactive", email: "inactive@lms.dev", roles: ["LEARNER"], active: false };

function page(items, { pageNumber = 0, totalPages = 1 } = {}) {
    return { items, page: pageNumber, size: 20, totalItems: items.length, totalPages };
}

function fakeApi(overrides = {}) {
    return {
        listUsers: jest.fn().mockResolvedValue(page([ME, TINA, IVAN])),
        updateUserStatus: jest.fn(),
        updateUserRoles: jest.fn(),
        ...overrides,
    };
}

// A stub client so AuthProvider can register its 401 handler without touching the real one.
const stubClient = { setUnauthorizedHandler: () => () => {} };

function renderPage(api) {
    saveSession({ accessToken: "test-token-not-a-real-jwt", user: ME });
    render(
        <AuthProvider authApi={{}} apiClient={stubClient}>
            <ManageUsersPage api={api} />
        </AuthProvider>,
    );
}

afterEach(() => clearSession());

test("lists users with their roles and status", async () => {
    const api = fakeApi();
    renderPage(api);

    expect(screen.getByText("Loading users...")).toBeInTheDocument();
    expect(await screen.findByText("Tina Turner")).toBeInTheDocument();
    expect(api.listUsers).toHaveBeenCalledWith({ search: "", page: 0, size: 20 });

    const tinaRow = screen.getByText("Tina Turner").closest("tr");
    expect(within(tinaRow).getByLabelText("TRAINER role for Tina Turner")).toBeChecked();
    expect(within(tinaRow).getByLabelText("ADMIN role for Tina Turner")).not.toBeChecked();
    expect(within(tinaRow).getByText("Active")).toBeInTheDocument();
    expect(within(screen.getByText("Ivan Inactive").closest("tr")).getByText("Inactive")).toBeInTheDocument();
});

test("my own row cannot be deactivated or lose ADMIN", async () => {
    renderPage(fakeApi());

    const myRow = (await screen.findByText(/Alice Admin/)).closest("tr");
    expect(within(myRow).getByText(/\(you\)/)).toBeInTheDocument();
    expect(within(myRow).getByRole("button", { name: "Deactivate Alice Admin" })).toBeDisabled();
    expect(within(myRow).getByLabelText("ADMIN role for Alice Admin")).toBeDisabled();
});

test("searching resets to the first page and sends the trimmed text", async () => {
    const api = fakeApi();
    renderPage(api);
    await screen.findByText("Tina Turner");

    fireEvent.change(screen.getByLabelText("Search users"), { target: { value: "  tina  " } });
    fireEvent.click(screen.getByRole("button", { name: "Search" }));

    await waitFor(() => expect(api.listUsers).toHaveBeenLastCalledWith({ search: "tina", page: 0, size: 20 }));
});

test("deactivating a user updates the row and shows a message", async () => {
    const api = fakeApi({ updateUserStatus: jest.fn().mockResolvedValue({ ...TINA, active: false }) });
    renderPage(api);
    await screen.findByText("Tina Turner");

    fireEvent.click(screen.getByRole("button", { name: "Deactivate Tina Turner" }));

    expect(await screen.findByRole("status")).toHaveTextContent("Tina Turner is now inactive.");
    expect(api.updateUserStatus).toHaveBeenCalledWith(3, false);
    expect(screen.getByRole("button", { name: "Activate Tina Turner" })).toBeEnabled();
});

test("activating an inactive user", async () => {
    const api = fakeApi({ updateUserStatus: jest.fn().mockResolvedValue({ ...IVAN, active: true }) });
    renderPage(api);
    await screen.findByText("Ivan Inactive");

    fireEvent.click(screen.getByRole("button", { name: "Activate Ivan Inactive" }));

    expect(await screen.findByRole("status")).toHaveTextContent("Ivan Inactive is now active.");
    expect(api.updateUserStatus).toHaveBeenCalledWith(15, true);
});

test("changing roles enables Save, sends roles in a fixed order and confirms", async () => {
    const api = fakeApi({
        updateUserRoles: jest.fn().mockResolvedValue({ ...TINA, roles: ["ADMIN", "TRAINER"] }),
    });
    renderPage(api);
    await screen.findByText("Tina Turner");

    const save = screen.getByRole("button", { name: "Save roles for Tina Turner" });
    expect(save).toBeDisabled();

    fireEvent.click(screen.getByLabelText("ADMIN role for Tina Turner"));
    expect(save).toBeEnabled();
    fireEvent.click(save);

    expect(await screen.findByRole("status")).toHaveTextContent(
        "Roles saved for Tina Turner. They apply at the user's next login.",
    );
    expect(api.updateUserRoles).toHaveBeenCalledWith(3, ["ADMIN", "TRAINER"]);
    expect(screen.getByLabelText("ADMIN role for Tina Turner")).toBeChecked();
    expect(screen.getByRole("button", { name: "Save roles for Tina Turner" })).toBeDisabled();
});

test("unticking every role keeps Save disabled, and ticking back undoes the change", async () => {
    renderPage(fakeApi());
    await screen.findByText("Tina Turner");
    const save = screen.getByRole("button", { name: "Save roles for Tina Turner" });

    fireEvent.click(screen.getByLabelText("TRAINER role for Tina Turner"));
    expect(save).toBeDisabled();

    fireEvent.click(screen.getByLabelText("TRAINER role for Tina Turner"));
    expect(save).toBeDisabled();
});

test("a backend rule shows a friendly error", async () => {
    const api = fakeApi({
        updateUserStatus: jest.fn().mockRejectedValue(
            new ApiError(409, "CANNOT_DEACTIVATE_SELF", "raw backend text"),
        ),
    });
    renderPage(api);
    await screen.findByText("Tina Turner");

    fireEvent.click(screen.getByRole("button", { name: "Deactivate Tina Turner" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("You cannot deactivate your own account.");
    expect(screen.queryByText("raw backend text")).not.toBeInTheDocument();
});

test("a failed load shows an error and no table", async () => {
    renderPage(fakeApi({ listUsers: jest.fn().mockRejectedValue(new ApiError(403, "FORBIDDEN", "no")) }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Only admins can manage users.");
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
});

test("an empty result says no users were found", async () => {
    renderPage(fakeApi({ listUsers: jest.fn().mockResolvedValue(page([])) }));

    expect(await screen.findByText("No users found.")).toBeInTheDocument();
    expect(screen.getByText("Page 1 of 1")).toBeInTheDocument();
});

test("Next and Previous move between pages", async () => {
    const api = fakeApi({
        listUsers: jest.fn()
            .mockResolvedValueOnce(page([ME], { pageNumber: 0, totalPages: 2 }))
            .mockResolvedValueOnce(page([TINA], { pageNumber: 1, totalPages: 2 }))
            .mockResolvedValueOnce(page([ME], { pageNumber: 0, totalPages: 2 })),
    });
    renderPage(api);
    await screen.findByText(/Alice Admin/);
    expect(screen.getByRole("button", { name: "Previous" })).toBeDisabled();

    fireEvent.click(screen.getByRole("button", { name: "Next" }));
    expect(await screen.findByText("Tina Turner")).toBeInTheDocument();
    expect(screen.getByText("Page 2 of 2")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Next" })).toBeDisabled();
    expect(api.listUsers).toHaveBeenLastCalledWith({ search: "", page: 1, size: 20 });

    fireEvent.click(screen.getByRole("button", { name: "Previous" }));
    expect(await screen.findByText(/Alice Admin/)).toBeInTheDocument();
});

test("messageFor maps codes and falls back to a generic message", () => {
    expect(messageFor(new ApiError(409, "CANNOT_REMOVE_OWN_ADMIN", "x"))).toBe("You cannot remove your own ADMIN role.");
    expect(messageFor(new ApiError(400, "VALIDATION_FAILED", "x"))).toBe("Pick at least one role.");
    expect(messageFor(new ApiError(404, "NOT_FOUND", "x"))).toBe("That user no longer exists. Refresh the list.");
    expect(messageFor(new Error("network down"))).toBe("Something went wrong. Please try again.");
    expect(messageFor(undefined)).toBe("Something went wrong. Please try again.");
});
