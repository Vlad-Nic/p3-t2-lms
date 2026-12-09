// Keeps the logged-in session for this browser tab only (sessionStorage):
// it disappears when the tab closes. Never log the token.
const KEY = "lms.session";

// expiresIn (seconds, from the login response) is turned into an expiry time, so an
// expired token is dropped instead of being sent to the backend.
export function saveSession({ accessToken, user, expiresIn }) {
    const session = { accessToken, user };
    if (typeof expiresIn === "number") {
        session.expiresAt = Date.now() + expiresIn * 1000;
    }
    sessionStorage.setItem(KEY, JSON.stringify(session));
}

export function loadSession() {
    let session;
    try {
        session = JSON.parse(sessionStorage.getItem(KEY));
    } catch {
        return null;
    }
    if (session?.expiresAt && Date.now() >= session.expiresAt) {
        clearSession();
        return null;
    }
    return session;
}

export function clearSession() {
    sessionStorage.removeItem(KEY);
}
