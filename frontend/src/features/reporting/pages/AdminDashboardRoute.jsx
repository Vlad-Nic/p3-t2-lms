import { USE_MOCK_API } from "../../../config/apiConfig.js";
import { getAdminDashboard } from "../services/adminTotalsApi.js";
import { useAuth } from "../../identity/auth/AuthContext.jsx";
import { useReportSummary } from "../hooks/useReportSummary.js";
import { previewSummary } from "../mocks/previewSummary.js";
import AdminDashboardPage from "./AdminDashboardPage.jsx";

function loadAdminSummary() {
    return getAdminDashboard();
}

export default function AdminDashboardRoute() {
    const { user } = useAuth();
    const report = useReportSummary(loadAdminSummary, USE_MOCK_API ? null : user.id);
    const props = USE_MOCK_API ? { summary: previewSummary } : report;

    return <AdminDashboardPage {...props} />;
}
