import { apiClient } from "../../../services/apiClient.js";

export const NOTIFICATION_PAGE_SIZE = 20;

export async function getNotifications(client = apiClient) {
    const page = await client.get(`/notifications?page=0&size=${NOTIFICATION_PAGE_SIZE}`);
    if (!page || !Array.isArray(page.content)) {
        throw new Error("Expected a page of notifications");
    }
    return page.content;
}

export function markNotificationRead(notificationId, client = apiClient) {
    return client.patch(`/notifications/${encodeURIComponent(notificationId)}/read`);
}

export function getNotificationPreferences(client = apiClient) {
    return client.get("/notifications/preferences");
}

export function updateNotificationPreferences(changes, client = apiClient) {
    return client.put("/notifications/preferences", changes);
}

export function getReportSummary(client = apiClient) {
    return client.get("/admin/reports/summary");
}

export async function getUnreadCount(client = apiClient) {
    const result = await client.get("/notifications/unread-count");
    const unread = result?.unread;
    if (!Number.isSafeInteger(unread) || unread < 0) {
        throw new Error("Expected an unread count");
    }
    return unread;
}
