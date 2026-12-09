// Route wrapper for /courses (Step 18). It loads the category list for the
// filter, then shows the catalogue with links to each course's details page.
// Kept separate so CourseCatalogPage stays easy to test with fake loaders.
import { useEffect, useState } from "react";
import CourseCatalogPage from "./CourseCatalogPage.jsx";
import {
    listCategories as defaultListCategories,
    searchCoursesPage as defaultLoadCoursesPage,
} from "../services/courseApi.js";

const courseHref = (course) => `/courses/${course.id}`;

// Step 22: the real app pages through GET /api/v1/courses (loadCoursesPage).
// Older tests can still pass a plain-array loadCourses instead.
export default function CourseCatalogRoute({
    listCategories = defaultListCategories,
    loadCourses,
    loadCoursesPage = defaultLoadCoursesPage,
}) {
    const [categories, setCategories] = useState([]);
    const [categoryError, setCategoryError] = useState(false);

    useEffect(() => {
        let current = true;
        // 100 is the server's page-size limit and covers every category for now.
        listCategories({ page: 0, size: 100 })
            .then((page) => {
                if (current) setCategories(page.items);
            })
            .catch(() => {
                // Courses can still be searched without the filter, so only say so.
                if (current) setCategoryError(true);
            });
        return () => {
            current = false;
        };
    }, [listCategories]);

    // A plain-array loader (tests) turns paging off; otherwise use the page loader.
    const loaderProps = loadCourses ? { loadCourses } : { loadCoursesPage };
    return (
        <>
            {categoryError && <p role="note">Categories could not be loaded. Showing all courses.</p>}
            <CourseCatalogPage categories={categories} courseHref={courseHref} {...loaderProps} />
        </>
    );
}
