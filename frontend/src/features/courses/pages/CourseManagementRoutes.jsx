// Route wrappers for the Step 20 management pages. They read the logged-in user
// (useAuth) and the URL (useParams) and pass plain props to the pages, so the
// pages themselves stay easy to test without an AuthProvider.
// ProtectedRoute in AppRoutes already limits who can open these URLs; the
// server checks every request again.
import { Link, useParams } from "react-router-dom";
import { useAuth } from "../../identity/auth/AuthContext.jsx";
import { hasAnyRole, ROLES } from "../../identity/auth/roles.js";
import ManageCoursesPage from "./ManageCoursesPage.jsx";
import CourseEditorPage from "./CourseEditorPage.jsx";
import ManageCategoriesPage from "./ManageCategoriesPage.jsx";
import CourseCatalogRoute from "./CourseCatalogRoute.jsx";

function useIsAdmin() {
    const { user } = useAuth();
    return hasAnyRole(user, [ROLES.ADMIN]);
}

export function ManageCoursesRoute() {
    return <ManageCoursesPage isAdmin={useIsAdmin()} />;
}

export function NewCourseRoute() {
    return <CourseEditorPage isAdmin={useIsAdmin()} />;
}

export function EditCourseRoute() {
    const { courseId } = useParams();
    // key: start fresh when moving from one course's editor to another.
    return <CourseEditorPage key={courseId} courseId={courseId} isAdmin={useIsAdmin()} />;
}

export function ManageCategoriesRoute() {
    return <ManageCategoriesPage />;
}

// /courses: the catalogue, plus a "Manage my courses" link for trainers and admins.
// (The shared nav bar is left unchanged so the team's NavBar tests stay as they are.)
export function CatalogueWithManageLink() {
    const { user } = useAuth();
    return (
        <>
            {hasAnyRole(user, [ROLES.TRAINER, ROLES.ADMIN]) && (
                <p><Link to="/courses/manage">Manage my courses</Link></p>
            )}
            <CourseCatalogRoute />
        </>
    );
}
