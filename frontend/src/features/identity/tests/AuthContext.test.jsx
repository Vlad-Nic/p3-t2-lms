import { render } from "@testing-library/react";
import { useAuth } from "../auth/AuthContext.jsx";

test("useAuth outside AuthProvider throws a clear error", () => {
    function Broken() {
        useAuth();
        return null;
    }
    const spy = jest.spyOn(console, "error").mockImplementation(() => {});
    expect(() => render(<Broken />)).toThrow("useAuth must be used inside <AuthProvider>");
    spy.mockRestore();
});

import { act, screen } from "@testing-library/react";
import { AuthProvider } from "../auth/AuthContext.jsx";
import { createApiClient } from "../../../services/apiClient.js";
import { saveSession, loadSession, clearSession } from "../services/session.js";

function WhoAmI() {
    const { user } = useAuth();
    return <p>{user ? `Signed in as ${user.firstName}` : "Signed out"}</p>;
}

test("a 401 from any backend call signs the user out", async () => {
    saveSession({ accessToken: "old-token", user: { id: 7, firstName: "Liam", roles: ["LEARNER"] } });
    const fetchImpl = jest.fn().mockResolvedValue({
        ok: false,
        status: 401,
        json: () => Promise.resolve({ code: "UNAUTHORIZED" }),
    });
    const client = createApiClient({ fetchImpl, getToken: () => "old-token" });

    render(
        <AuthProvider authApi={{}} apiClient={client}>
            <WhoAmI />
        </AuthProvider>,
    );
    expect(screen.getByText("Signed in as Liam")).toBeInTheDocument();

    await act(async () => {
        await client.get("/users/me").catch(() => {});
    });

    expect(screen.getByText("Signed out")).toBeInTheDocument();
    expect(loadSession()).toBeNull();
    clearSession();
});

test("unmounting the provider removes its 401 handler", async () => {
    const fetchImpl = jest.fn().mockResolvedValue({ ok: false, status: 401, json: () => Promise.resolve({}) });
    const client = createApiClient({ fetchImpl, getToken: () => null });
    const spy = jest.spyOn(client, "setUnauthorizedHandler");

    const { unmount } = render(
        <AuthProvider authApi={{}} apiClient={client}>
            <WhoAmI />
        </AuthProvider>,
    );
    unmount();

    expect(spy).toHaveBeenCalledTimes(1);
    await expect(client.get("/x")).rejects.toMatchObject({ status: 401 });
});
