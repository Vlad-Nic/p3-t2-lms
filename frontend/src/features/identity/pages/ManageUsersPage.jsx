import { useCallback, useEffect, useState } from "react";
import { useAuth } from "../auth/AuthContext.jsx";
import { ALL_ROLES, ROLES } from "../auth/roles.js";
import { adminUserApi } from "../services/adminUserApi.js";

const PAGE_SIZE = 20;

// Friendly text for the error codes the backend sends. Raw backend messages are never shown.
const ERROR_MESSAGES = {
    CANNOT_DEACTIVATE_SELF: "You cannot deactivate your own account.",
    CANNOT_REMOVE_OWN_ADMIN: "You cannot remove your own ADMIN role.",
    VALIDATION_FAILED: "Pick at least one role.",
    NOT_FOUND: "That user no longer exists. Refresh the list.",
};

export function messageFor(error) {
    if (error?.code && ERROR_MESSAGES[error.code]) {
        return ERROR_MESSAGES[error.code];
    }
    if (error?.status === 403) {
        return "Only admins can manage users.";
    }
    return "Something went wrong. Please try again.";
}

function fullName(user) {
    return `${user.firstName} ${user.lastName}`;
}

function sameRoles(a, b) {
    return a.length === b.length && a.every((role) => b.includes(role));
}

// M1 admin page: search users, activate/deactivate accounts and change roles.
// The backend enforces every rule again (ADMIN only, no self-deactivation, keep own ADMIN).
export default function ManageUsersPage({ api = adminUserApi, pageSize = PAGE_SIZE }) {
    const { user: me } = useAuth();
    const [searchText, setSearchText] = useState("");
    const [query, setQuery] = useState("");
    const [page, setPage] = useState(0);
    const [result, setResult] = useState(null);
    const [drafts, setDrafts] = useState({});
    const [loading, setLoading] = useState(true);
    const [busyId, setBusyId] = useState(null);
    const [error, setError] = useState("");
    const [notice, setNotice] = useState("");

    const load = useCallback(async () => {
        setLoading(true);
        setError("");
        try {
            setResult(await api.listUsers({ search: query, page, size: pageSize }));
            setDrafts({});
        } catch (err) {
            setResult(null);
            setError(messageFor(err));
        } finally {
            setLoading(false);
        }
    }, [api, query, page, pageSize]);

    useEffect(() => {
        load();
    }, [load]);

    function replaceUser(updated) {
        setResult((prev) => ({
            ...prev,
            items: prev.items.map((item) => (item.id === updated.id ? updated : item)),
        }));
        setDrafts((prev) => {
            const next = { ...prev };
            delete next[updated.id];
            return next;
        });
    }

    async function run(userId, action) {
        setBusyId(userId);
        setError("");
        setNotice("");
        try {
            await action();
        } catch (err) {
            setError(messageFor(err));
        } finally {
            setBusyId(null);
        }
    }

    const rolesOf = (user) => drafts[user.id] ?? user.roles;
    const rolesChanged = (user) => drafts[user.id] !== undefined && !sameRoles(drafts[user.id], user.roles);

    function toggleRole(user, role) {
        const current = rolesOf(user);
        const next = current.includes(role)
            ? current.filter((r) => r !== role)
            : ALL_ROLES.filter((r) => current.includes(r) || r === role);
        setDrafts((prev) => ({ ...prev, [user.id]: next }));
    }

    function toggleStatus(user) {
        return run(user.id, async () => {
            const updated = await api.updateUserStatus(user.id, !user.active);
            replaceUser(updated);
            setNotice(`${fullName(updated)} is now ${updated.active ? "active" : "inactive"}.`);
        });
    }

    function saveRoles(user) {
        return run(user.id, async () => {
            const updated = await api.updateUserRoles(user.id, rolesOf(user));
            replaceUser(updated);
            setNotice(`Roles saved for ${fullName(updated)}. They apply at the user's next login.`);
        });
    }

    function submitSearch(event) {
        event.preventDefault();
        setPage(0);
        setQuery(searchText.trim());
    }

    const items = result?.items ?? [];
    const totalPages = Math.max(result?.totalPages ?? 1, 1);

    return (
        <section style={styles.page}>
            <h1>Manage users</h1>

            <form onSubmit={submitSearch} style={styles.search}>
                <label htmlFor="user-search">Search users</label>
                <input
                    id="user-search"
                    type="search"
                    placeholder="Name or email"
                    value={searchText}
                    onChange={(event) => setSearchText(event.target.value)}
                />
                <button type="submit">Search</button>
            </form>

            {error && <p role="alert" style={styles.error}>{error}</p>}
            {notice && <p role="status" style={styles.notice}>{notice}</p>}

            {loading && <p>Loading users...</p>}

            {!loading && result && items.length === 0 && <p>No users found.</p>}

            {!loading && items.length > 0 && (
                <table style={styles.table}>
                    <thead>
                        <tr>
                            <th style={styles.cell}>Name</th>
                            <th style={styles.cell}>Email</th>
                            <th style={styles.cell}>Roles</th>
                            <th style={styles.cell}>Status</th>
                            <th style={styles.cell}>Actions</th>
                        </tr>
                    </thead>
                    <tbody>
                        {items.map((user) => {
                            const isMe = user.id === me?.id;
                            const busy = busyId === user.id;
                            const roles = rolesOf(user);
                            return (
                                <tr key={user.id}>
                                    <td style={styles.cell}>
                                        {fullName(user)}
                                        {isMe && " (you)"}
                                    </td>
                                    <td style={styles.cell}>{user.email}</td>
                                    <td style={styles.cell}>
                                        {ALL_ROLES.map((role) => (
                                            <label key={role} style={styles.role}>
                                                <input
                                                    type="checkbox"
                                                    aria-label={`${role} role for ${fullName(user)}`}
                                                    checked={roles.includes(role)}
                                                    disabled={busy || (isMe && role === ROLES.ADMIN)}
                                                    onChange={() => toggleRole(user, role)}
                                                />
                                                {role}
                                            </label>
                                        ))}
                                    </td>
                                    <td style={styles.cell}>{user.active ? "Active" : "Inactive"}</td>
                                    <td style={styles.cell}>
                                        <button
                                            type="button"
                                            onClick={() => saveRoles(user)}
                                            disabled={busy || !rolesChanged(user) || roles.length === 0}
                                            aria-label={`Save roles for ${fullName(user)}`}
                                        >
                                            Save roles
                                        </button>{" "}
                                        <button
                                            type="button"
                                            onClick={() => toggleStatus(user)}
                                            disabled={busy || (isMe && user.active)}
                                            aria-label={`${user.active ? "Deactivate" : "Activate"} ${fullName(user)}`}
                                        >
                                            {user.active ? "Deactivate" : "Activate"}
                                        </button>
                                    </td>
                                </tr>
                            );
                        })}
                    </tbody>
                </table>
            )}

            {!loading && result && (
                <nav aria-label="Pagination" style={styles.pager}>
                    <button type="button" onClick={() => setPage((p) => p - 1)} disabled={page === 0}>
                        Previous
                    </button>
                    <span>
                        Page {page + 1} of {totalPages}
                    </span>
                    <button type="button" onClick={() => setPage((p) => p + 1)} disabled={page + 1 >= totalPages}>
                        Next
                    </button>
                </nav>
            )}
        </section>
    );
}

const styles = {
    page: { padding: "1rem 0" },
    search: { display: "flex", gap: "0.5rem", alignItems: "center", marginBottom: "1rem" },
    error: { color: "#a34532" },
    notice: { color: "#236b63" },
    table: { borderCollapse: "collapse", width: "100%" },
    cell: { border: "1px solid #d9d6c8", padding: "0.5rem", textAlign: "left" },
    role: { marginRight: "0.75rem", whiteSpace: "nowrap" },
    pager: { display: "flex", gap: "1rem", alignItems: "center", marginTop: "1rem" },
};
