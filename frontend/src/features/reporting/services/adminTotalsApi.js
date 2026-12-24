import { apiClient } from "../../../services/apiClient.js";
import { getReportSummary } from "../../notifications/services/notificationApi.js";

function countOrNull(value) {
    return Number.isSafeInteger(value) && value >= 0 ? value : null;
}

async function totalOrNull(load) {
    try {
        return countOrNull(await load());
    } catch {
        return null;
    }
}

export function getUserTotal(client = apiClient) {
    return client.get("/admin/users?page=0&size=1").then((page) => page?.totalItems);
}

export function getCourseTotal(client = apiClient) {
    return client.get("/courses/manage?page=0&size=1").then((page) => page?.totalElements);
}

export async function getAdminDashboard() {
    const [summary, totalUsers, totalCourses] = await Promise.all([
        getReportSummary(),
        totalOrNull(getUserTotal),
        totalOrNull(getCourseTotal),
    ]);
    return { ...summary, totalUsers, totalCourses };
}
