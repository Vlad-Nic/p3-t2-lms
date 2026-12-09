// Course catalogue: connect search, category filtering, requests and course cards.
import { useEffect, useState } from "react";
import CourseSearchBar from "../components/molecules/CourseSearchBar.jsx";
import CourseFilters from "../components/molecules/CourseFilters.jsx";
import CourseList from "../components/organisms/CourseList.jsx";
import { searchCourses } from "../services/courseApi.js";
import "../styles/courses.css";

// Validate the minimal list-item shape used in this frontend lesson.
// Backend permissions and the final pagination contract are separate work.
function isCourseSummary(course) {
    return (
        course !== null &&
        typeof course === "object" &&
        !Array.isArray(course) &&
        ((typeof course.id === "string" && course.id.trim().length > 0) ||
            (typeof course.id === "number" && Number.isFinite(course.id))) &&
        typeof course.title === "string" &&
        typeof course.description === "string"
    );
}

// Step 22: a page envelope from GET /api/v1/courses must have a valid items array
// and whole-number page counts. Anything else is shown as an error.
function isCoursePage(result) {
    return (
        result !== null &&
        typeof result === "object" &&
        Array.isArray(result.items) &&
        Number.isSafeInteger(result.totalElements) && result.totalElements >= 0 &&
        Number.isSafeInteger(result.totalPages) && result.totalPages >= 0
    );
}

// Courses per catalogue page (the server allows up to 100).
export const CATALOGUE_PAGE_SIZE = 12;

// Two ways to load courses:
//  - loadCoursesPage (Step 22, used by the /courses route): gets one server page
//    { items, page, size, totalElements, totalPages } and shows Previous / Next.
//  - loadCourses (older lessons and tests): returns a plain array, no paging.
// courseHref (optional) turns each card title into a link to its details page.
export default function CourseCatalogPage({
                                              loadCourses = searchCourses,
                                              loadCoursesPage,
                                              categories = [],
                                              courseHref,
                                          }) {
    // The page controls both inputs; the reusable children report changes through props.
    const [query, setQuery] = useState("");
    const [categoryId, setCategoryId] = useState("");
    const [pageIndex, setPageIndex] = useState(0);
    const [retryCount, setRetryCount] = useState(0);

    // Keep request status and results together, clearing old results on each new request.
    // totalPages/totalElements stay 0 in array mode, so no page controls appear.
    const [request, setRequest] = useState({
        status: "loading",
        courses: [],
        totalPages: 0,
        totalElements: 0,
    });

    // A new search or category always starts again from the first page.
    function changeQuery(value) {
        setQuery(value);
        setPageIndex(0);
    }

    function changeCategory(value) {
        setCategoryId(value);
        setPageIndex(0);
    }

    useEffect(() => {
        let isCurrentRequest = true;
        setRequest({ status: "loading", courses: [], totalPages: 0, totalElements: 0 });

        async function loadCatalogue() {
            try {
                let courses;
                let totalPages = 0;
                let totalElements = 0;
                if (loadCoursesPage) {
                    const result = await loadCoursesPage({
                        query, categoryId, page: pageIndex, size: CATALOGUE_PAGE_SIZE,
                    });
                    if (!isCoursePage(result)) {
                        throw new Error("Invalid catalogue page.");
                    }
                    ({ totalPages, totalElements } = result);
                    courses = result.items;
                } else {
                    courses = await loadCourses({ query, categoryId });
                }

                // Invalid data or duplicate IDs must produce an error, not broken course cards.
                if (
                    !Array.isArray(courses) ||
                    !courses.every(isCourseSummary) ||
                    new Set(courses.map((course) => String(course.id))).size !== courses.length
                ) {
                    throw new Error("Invalid catalogue response.");
                }

                if (isCurrentRequest) {
                    setRequest({ status: "success", courses, totalPages, totalElements });
                }
            } catch {
                // Never disguise a failed request by displaying fixture data.
                if (isCurrentRequest) {
                    setRequest({ status: "error", courses: [], totalPages: 0, totalElements: 0 });
                }
            }
        }

        loadCatalogue();

        // A late result or failure cannot replace results from a newer search.
        return () => {
            isCurrentRequest = false;
        };
    }, [query, categoryId, pageIndex, retryCount, loadCourses, loadCoursesPage]);

    const showPager = request.status === "success" && request.totalPages > 1;

    // Keep the controls visible while loading and after errors.
    // Step 25: class names only add the "Fieldwork" look (styles/courses.css).
    return (
        <section aria-label="Course catalogue" className="m2-courses m2-catalogue">
            <h1>Course catalogue</h1>
            <p className="m2-catalogue__tagline">Find a course worth building.</p>
            <p className="m2-catalogue__subtitle">Practical skills, clearly described.</p>

            <div className="m2-catalogue__controls">
                <CourseSearchBar value={query} onChange={changeQuery} />
                <CourseFilters
                    categories={categories}
                    value={categoryId}
                    onChange={changeCategory}
                />
            </div>

            {/* Skeleton cards are decorative (aria-hidden); the status text is announced. */}
            {request.status === "loading" && (
                <>
                    <p role="status">Loading courses...</p>
                    <div className="m2-card-grid" aria-hidden="true">
                        <div className="m2-skeleton" />
                        <div className="m2-skeleton" />
                        <div className="m2-skeleton" />
                    </div>
                </>
            )}

            {request.status === "error" && (
                <div>
                    <p role="alert">Unable to load courses. Please try again.</p>
                    <button
                        type="button"
                        onClick={() => setRetryCount((count) => count + 1)}
                    >
                        Retry
                    </button>
                </div>
            )}

            {request.status === "success" && (
                <CourseList courses={request.courses} courseHref={courseHref} />
            )}

            {/* Step 22: Previous / Next only when there is more than one page.
                Retry after an error asks for the same page again. */}
            {showPager && (
                <nav aria-label="Catalogue pages" className="m2-pager">
                    <button
                        type="button"
                        onClick={() => setPageIndex((index) => index - 1)}
                        disabled={pageIndex === 0}
                    >
                        Previous page
                    </button>
                    <span>
                        Page {pageIndex + 1} of {request.totalPages} ({request.totalElements} courses)
                    </span>
                    <button
                        type="button"
                        onClick={() => setPageIndex((index) => index + 1)}
                        disabled={pageIndex + 1 >= request.totalPages}
                    >
                        Next page
                    </button>
                </nav>
            )}
        </section>
    );
}
