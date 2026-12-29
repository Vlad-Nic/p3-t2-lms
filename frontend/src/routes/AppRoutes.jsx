import { Navigate, Route, Routes } from "react-router-dom";
import { useAuth } from "../features/identity/auth/AuthContext.jsx";
import ProtectedRoute from "../features/identity/auth/ProtectedRoute.jsx";
import { homePathFor, ROLES } from "../features/identity/auth/roles.js";
import LoginRoute from "../features/identity/pages/LoginRoute.jsx";
import RegisterRoute from "../features/identity/pages/RegisterRoute.jsx";
import AppLayout from "../components/templates/AppLayout.jsx";
import DashboardPage from "../pages/DashboardPage.jsx";
import ForbiddenPage from "../pages/ForbiddenPage.jsx";
import NotFoundPage from "../pages/NotFoundPage.jsx";
import AdminDashboardRoute from "../features/reporting/pages/AdminDashboardRoute.jsx";
import NotificationPreferencesPage from "../features/notifications/pages/NotificationPreferencesPage.jsx";
import MyLearningPage from "../features/enrollments/pages/MyLearningPage.jsx";
import LearnerAssessmentsPage from "../features/enrollments/pages/LearnerAssessmentsPage.jsx";
import CourseReviewsRoute from "../features/reviews/pages/CourseReviewsRoute.jsx";
import ReviewModerationPage from "../features/reviews/pages/ReviewModerationPage.jsx";
import AssistantPage from "../features/assistant/pages/AssistantPage.jsx";
import TrainerAssessmentsPage from "../features/enrollments/pages/TrainerAssessmentsPage.jsx";
import { rolesFor } from "../config/navigation.js";
import TrainerContentManagerPage from "../pages/TrainerContentManagerPage.jsx";
import ManageUsersPage from "../features/identity/pages/ManageUsersPage.jsx";
import CourseContentPage from "../pages/CourseContentPage";
import {
    CatalogueWithManageLink,
    EditCourseRoute,
    ManageCategoriesRoute,
    ManageCoursesRoute,
    NewCourseRoute,
} from "../features/courses/pages/CourseManagementRoutes.jsx";
import CourseDetailsRoute from "../features/courses/pages/CourseDetailsRoute.jsx";

function HomeRedirect() {
    const { user } = useAuth();
    return <Navigate to={user ? homePathFor(user) : "/login"} replace />;
}

// All app routes in one place. Modules: replace a PlaceholderPage with your page
// and keep the roles in src/config/navigation.js up to date.
export default function AppRoutes() {
    return (
        <Routes>
            <Route path="/" element={<HomeRedirect />} />
            <Route path="/login" element={<LoginRoute />} />
            <Route path="/register" element={<RegisterRoute />} />
            <Route path="/forbidden" element={<ForbiddenPage />} />

            <Route element={<ProtectedRoute />}>
                <Route element={<AppLayout />}>
                    <Route path="/dashboard" element={<DashboardPage />} />
                    <Route path="/notifications/preferences" element={<NotificationPreferencesPage />} />
                    {/* M2: course catalogue and course details (any logged-in user) */}
                    <Route path="/courses" element={<CatalogueWithManageLink />} />
                    <Route path="/courses/:courseId" element={<CourseDetailsRoute />} />
                    {/* M5: reviews and rating for one course */}
                    <Route path="/courses/:courseId/reviews" element={<CourseReviewsRoute />} />
                    <Route path="/assistant" element={<AssistantPage />} />
                    {/* M2 Step 20: course management (trainer or admin). /courses/manage, /courses/new
                        and /courses/categories are fixed paths, so React Router picks them over /courses/:courseId. */}
                    <Route element={<ProtectedRoute allowedRoles={[ROLES.TRAINER, ROLES.ADMIN]} />}>
                        <Route path="/courses/manage" element={<ManageCoursesRoute />} />
                        <Route path="/courses/new" element={<NewCourseRoute />} />
                        <Route path="/courses/:courseId/edit" element={<EditCourseRoute />} />
                    </Route>
                    {/* M2 Step 20: category management (admin only) */}
                    <Route element={<ProtectedRoute allowedRoles={[ROLES.ADMIN]} />}>
                        <Route path="/courses/categories" element={<ManageCategoriesRoute />} />
                    </Route>

                    <Route element={<ProtectedRoute allowedRoles={rolesFor("/my-learning")} />}>
                        <Route path="/my-learning" element={<MyLearningPage />}/>
                        <Route path="/my-learning/:courseId/assessments" element={<LearnerAssessmentsPage />}/>
						<Route path="/my-learning/:courseId/content" element={<CourseContentPage />} />
                    </Route>

					<Route element={<ProtectedRoute allowedRoles={rolesFor("/trainer")} />}>
					    <Route path="/trainer" element={<TrainerContentManagerPage />} />
					</Route>

                    <Route element={<ProtectedRoute allowedRoles={rolesFor("/trainer/assessments")} />}>
                        <Route path="/trainer/assessments" element={<TrainerAssessmentsPage />} />
                    </Route>

                    <Route element={<ProtectedRoute allowedRoles={rolesFor("/admin")} />}>
                        <Route path="/admin" element={<AdminDashboardRoute />} />
                    </Route>
                    <Route element={<ProtectedRoute allowedRoles={rolesFor("/admin/users")} />}>
                        {/* M1: admin user management */}
                        <Route path="/admin/users" element={<ManageUsersPage />} />
                    </Route>
                    <Route element={<ProtectedRoute allowedRoles={rolesFor("/admin/reviews")} />}>
                        {/* M5: approve or hide submitted reviews */}
                        <Route path="/admin/reviews" element={<ReviewModerationPage />} />
                    </Route>
                </Route>
            </Route>

            <Route path="*" element={<NotFoundPage />} />
        </Routes>
    );
}
