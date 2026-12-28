import { useEffect, useRef, useState } from "react";
import Button from "../../../components/atoms/Button.jsx";
import ModerationQueueItem from "../components/molecules/ModerationQueueItem.jsx";
import { getCourseTitle, getReviewsForModeration, moderateReview } from "../services/reviewApi.js";
import "../reviews.css";

const FILTERS = [
    { value: "", label: "All reviews" },
    { value: "VISIBLE", label: "Visible" },
    { value: "HIDDEN", label: "Hidden" },
];

const RESULT_MESSAGES = {
    VISIBLE: "Review is visible again.",
    HIDDEN: "Review hidden.",
};

const EMPTY_MESSAGES = {
    "": "No reviews yet.",
    VISIBLE: "No visible reviews.",
    HIDDEN: "No hidden reviews.",
};

export default function ReviewModerationPage({
    loadReviews = getReviewsForModeration,
    loadCourseTitle = getCourseTitle,
    moderate = moderateReview,
}) {
    const [filter, setFilter] = useState("");
    const [state, setState] = useState({ status: "loading", reviews: [], page: 0, totalPages: 0 });
    const [loadingMore, setLoadingMore] = useState(false);
    const [titles, setTitles] = useState({});
    const [pendingId, setPendingId] = useState(null);
    const [notice, setNotice] = useState(null);
    const pendingRef = useRef(false);
    const requestedTitles = useRef(new Set());
    const generation = useRef(0);

    useEffect(() => {
        const current = ++generation.current;
        setState({ status: "loading", reviews: [], page: 0, totalPages: 0 });

        loadReviews({ status: filter, page: 0 })
            .then((page) => {
                if (current === generation.current) {
                    setState({ status: "success", reviews: page.content, page: 0, totalPages: page.totalPages });
                }
            })
            .catch(() => {
                if (current === generation.current) {
                    setState({ status: "error", reviews: [], page: 0, totalPages: 0 });
                }
            });

        return () => {
            generation.current += 1;
        };
    }, [filter, loadReviews]);

    useEffect(() => {
        const missing = [...new Set(state.reviews.map((review) => review.courseId))]
            .filter((courseId) => !requestedTitles.current.has(courseId));
        for (const courseId of missing) {
            requestedTitles.current.add(courseId);
            loadCourseTitle(courseId)
                .then((title) => {
                    if (title) setTitles((previous) => ({ ...previous, [courseId]: title }));
                })
                .catch(() => {});
        }
    }, [state.reviews, loadCourseTitle]);

    async function handleLoadMore() {
        const current = generation.current;
        const next = state.page + 1;
        setLoadingMore(true);
        setNotice(null);
        try {
            const page = await loadReviews({ status: filter, page: next });
            if (current !== generation.current) return;
            setState((previous) => {
                const seen = new Set(previous.reviews.map((review) => review.id));
                return {
                    ...previous,
                    reviews: [...previous.reviews, ...page.content.filter((review) => !seen.has(review.id))],
                    page: next,
                    totalPages: page.totalPages,
                };
            });
        } catch {
            if (current === generation.current) {
                setNotice({ type: "error", message: "Could not load more reviews. Please try again." });
            }
        } finally {
            if (current === generation.current) setLoadingMore(false);
        }
    }

    async function handleModerate(review, status) {
        if (pendingRef.current) return;
        pendingRef.current = true;
        setPendingId(review.id);
        setNotice(null);
        try {
            const updated = await moderate(review.id, status);
            const moderationStatus = updated?.moderationStatus ?? status;
            setState((previous) => ({
                ...previous,
                reviews: previous.reviews
                    .map((item) => (item.id === review.id ? { ...item, moderationStatus } : item))
                    .filter((item) => !filter || item.moderationStatus === filter),
            }));
            setNotice({ type: "success", message: RESULT_MESSAGES[moderationStatus] });
        } catch {
            setNotice({ type: "error", message: "Could not update the review. Please try again." });
        } finally {
            pendingRef.current = false;
            setPendingId(null);
        }
    }

    const hasMore = state.status === "success" && state.page + 1 < state.totalPages;

    return (
        <section aria-labelledby="moderation-heading" className="m4-theme m4-page m5-reviews">
            <p className="m5-eyebrow">FIELDWORK / REVIEW MODERATION</p>
            <header className="m4-page-header">
                <h1 id="moderation-heading" className="m4-page-title">Review moderation</h1>
                <p className="m4-page-description">
                    Reviews go live as soon as a learner posts them. Hide any that break the rules, or show a hidden one again.
                </p>
            </header>

            <div className="m5-filter" role="group" aria-label="Filter reviews">
                {FILTERS.map(({ value, label }) => (
                    <Button
                        key={label}
                        className={filter === value ? "m4-button-primary" : "m4-button-secondary"}
                        aria-pressed={filter === value}
                        onClick={() => {
                            setNotice(null);
                            setFilter(value);
                        }}
                    >
                        {label}
                    </Button>
                ))}
            </div>

            {notice?.type === "success" && (
                <p role="status" className="m4-feedback-message m4-feedback-message--success">{notice.message}</p>
            )}
            {notice?.type === "error" && (
                <p role="alert" className="m4-feedback-message m4-feedback-message--error">{notice.message}</p>
            )}

            {state.status === "loading" && <p role="status">Loading reviews...</p>}
            {state.status === "error" && <p role="alert">Unable to load reviews for moderation.</p>}
            {state.status === "success" && state.reviews.length === 0 && (
                <p className="m4-card m5-empty">{EMPTY_MESSAGES[filter]}</p>
            )}
            {state.status === "success" && state.reviews.length > 0 && (
                <ul aria-label="Reviews to moderate" className="review-list">
                    {state.reviews.map((review) => (
                        <ModerationQueueItem
                            key={review.id}
                            review={review}
                            courseTitle={titles[review.courseId]}
                            busy={pendingId !== null}
                            onModerate={handleModerate}
                        />
                    ))}
                </ul>
            )}
            {hasMore && (
                <Button className="m4-button-secondary m5-load-more" disabled={loadingMore} onClick={handleLoadMore}>
                    {loadingMore ? "Loading..." : "Show more reviews"}
                </Button>
            )}
        </section>
    );
}
