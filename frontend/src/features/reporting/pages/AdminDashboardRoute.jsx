import { USE_MOCK_API } from "../../../config/apiConfig.js";
import { getReportSummary } from "../../notifications/services/notificationApi.js";
import { useAuth } from "../../identity/auth/AuthContext.jsx";
import { useReportSummary } from "../hooks/useReportSummary.js";
import { previewSummary } from "../mocks/previewSummary.js";
import AdminDashboardPage from "./AdminDashboardPage.jsx";

function loadAdminSummary() {
    return getReportSummary();
}

export default function AdminDashboardRoute() {
    const { user } = useAuth();
    const report = useReportSummary(loadAdminSummary, USE_MOCK_API ? null : user.id);
    const props = USE_MOCK_API ? { summary: previewSummary } : report;

    return <AdminDashboardPage {...props} />;
}
