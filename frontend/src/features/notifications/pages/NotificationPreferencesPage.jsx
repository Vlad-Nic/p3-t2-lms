import { useEffect, useState } from "react";
import { NOTIFICATION_TYPES } from "../notificationTypes.js";
import {
    getNotificationPreferences,
    updateNotificationPreferences,
} from "../services/notificationApi.js";
import "./NotificationPreferencesPage.css";

function isPreferenceMap(value) {
    return (
        Boolean(value) &&
        typeof value === "object" &&
        NOTIFICATION_TYPES.every(({ type }) => typeof value[type] === "boolean")
    );
}

export default function NotificationPreferencesPage({
    loadPreferences = getNotificationPreferences,
    savePreference = updateNotificationPreferences,
}) {
    const [state, setState] = useState({ status: "loading", preferences: null });
    const [savingType, setSavingType] = useState(null);
    const [notice, setNotice] = useState(null);

    useEffect(() => {
        let current = true;

        async function load() {
            try {
                const preferences = await loadPreferences();
                if (!isPreferenceMap(preferences)) {
                    throw new Error("Unexpected preferences");
                }
                if (current) setState({ status: "success", preferences });
            } catch {
                if (current) setState({ status: "error", preferences: null });
            }
        }

        void load();
        return () => {
            current = false;
        };
    }, [loadPreferences]);

    async function handleToggle(type, enabled) {
        if (savingType) return;
        setSavingType(type);
        setNotice(null);
        try {
            const updated = await savePreference({ [type]: enabled });
            if (!isPreferenceMap(updated)) {
                throw new Error("Unexpected preferences");
            }
            setState({ status: "success", preferences: updated });
            setNotice({ kind: "success", message: "Preferences saved." });
        } catch {
            setNotice({ kind: "error", message: "Could not save that change. Try again." });
        } finally {
            setSavingType(null);
        }
    }

    return (
        <section className="m6-preferences" aria-labelledby="m6-preferences-title">
            <header className="m6-preferences__header">
                <h2 id="m6-preferences-title">Notification settings</h2>
                <p>Choose which notifications you get. Everything is on until you turn it off.</p>
            </header>

            {state.status === "loading" && (
                <p className="m6-preferences__message" role="status">Loading your settings...</p>
            )}

            {state.status === "error" && (
                <p className="m6-preferences__message m6-preferences__message--error" role="alert">
                    Your notification settings are unavailable.
                </p>
            )}

            {state.status === "success" && (
                <fieldset className="m6-preferences__list" disabled={Boolean(savingType)}>
                    <legend className="m6-preferences__legend">Send me a notification when</legend>
                    {NOTIFICATION_TYPES.map(({ type, label, description }) => (
                        <label key={type} className="m6-preferences__option">
                            <input
                                type="checkbox"
                                checked={state.preferences[type]}
                                aria-describedby={`m6-pref-${type}`}
                                onChange={(event) => handleToggle(type, event.target.checked)}
                            />
                            <span className="m6-preferences__text">
                                <span className="m6-preferences__label">{label}</span>
                                <span id={`m6-pref-${type}`} className="m6-preferences__description">
                                    {description}
                                </span>
                            </span>
                            {savingType === type && (
                                <span className="m6-preferences__saving" role="status">Saving...</span>
                            )}
                        </label>
                    ))}
                </fieldset>
            )}

            {notice && (
                <p
                    className={`m6-preferences__message m6-preferences__message--${notice.kind}`}
                    role={notice.kind === "error" ? "alert" : "status"}
                >
                    {notice.message}
                </p>
            )}
        </section>
    );
}
