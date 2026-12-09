import { saveSession, loadSession, clearSession } from "../services/session.js";

afterEach(() => clearSession());

test("saves, loads and clears the session", () => {
    expect(loadSession()).toBeNull();
    saveSession({ accessToken: "t", user: { id: 1 }, extra: "ignored" });
    expect(loadSession()).toEqual({ accessToken: "t", user: { id: 1 } });
    clearSession();
    expect(loadSession()).toBeNull();
});

test("corrupted storage is treated as no session", () => {
    sessionStorage.setItem("lms.session", "{not json");
    expect(loadSession()).toBeNull();
});

test("expiresIn from the login response sets an expiry time", () => {
    jest.spyOn(Date, "now").mockReturnValue(1_000_000);
    saveSession({ accessToken: "t", user: { id: 1 }, expiresIn: 3600 });

    expect(loadSession()).toEqual({ accessToken: "t", user: { id: 1 }, expiresAt: 1_000_000 + 3_600_000 });
    Date.now.mockRestore();
});

test("an expired session is dropped and removed from storage", () => {
    jest.spyOn(Date, "now").mockReturnValue(1_000_000);
    saveSession({ accessToken: "t", user: { id: 1 }, expiresIn: 60 });

    Date.now.mockReturnValue(1_000_000 + 60_000);
    expect(loadSession()).toBeNull();
    expect(sessionStorage.getItem("lms.session")).toBeNull();
    Date.now.mockRestore();
});
