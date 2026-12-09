import { useEffect, useRef, useState } from "react";
import ModerationQueueItem from "../components/molecules/ModerationQueueItem.jsx";
import { getModerationQueue, moderateReview } from "../services/reviewApi.js";
import "../reviews.css";

const RESULT_MESSAGES = {
    PUBLISHED: "Review published.",
    HIDDEN: "Review hidden.",
};

export default function ReviewModerationPage({ loadQueue = getModerationQueue, moderate = moderateReview }) {
    const [state, setState] = useState({ status: "loading", reviews: [] });
    const [pendingId, setPendingId] = useState(null);
    const pendingRef = useRef(false);
    const [notice, setNotice] = useState(null);

    useEffect(() => {
        let current = true;

        loadQueue()
            .then((reviews) => {
                if (current) setState({ status: "success", reviews: Array.isArray(reviews) ? reviews : [] });
            })
            .catch(() => {
                if (current) setState({ status: "error", reviews: [] });
            });

        return () => {
            current = false;
        };
    }, [loadQueue]);

    async function handleModerate(review, status) {
        if (pendingRef.current) return;
        pendingRef.current = true;
        setPendingId(review.id);
        setNotice(null);
        try {
            await moderate(review.id, status);
            setState((prev) => ({ ...prev, reviews: prev.reviews.filter((r) => r.id !== review.id) }));
            setNotice({ type: "success", message: RESULT_MESSAGES[status] });
        } catch {
            setNotice({ type: "error", message: "Could not update the review. Please try again." });
        } finally {
            pendingRef.current = false;
            setPendingId(null);
        }
    }

    return (
        <section aria-labelledby="moderation-heading" className="m4-theme m4-page m5-reviews">
            <p className="m5-eyebrow">FIELDWORK / REVIEW MODERATION</p>
            <header className="m4-page-header">
                <h1 id="moderation-heading" className="m4-page-title">Review moderation</h1>
                <p className="m4-page-description">Reviews stay hidden from learners until you publish them.</p>
            </header>

            {notice?.type === "success" && (
                <p role="status" className="m4-feedback-message m4-feedback-message--success">{notice.message}</p>
            )}
            {notice?.type === "error" && (
                <p role="alert" className="m4-feedback-message m4-feedback-message--error">{notice.message}</p>
            )}

            {state.status === "loading" && <p role="status">Loading reviews...</p>}
            {state.status === "error" && <p role="alert">Unable to load the moderation queue.</p>}
            {state.status === "success" && state.reviews.length === 0 && (
                <p className="m4-card m5-empty">No reviews waiting for moderation.</p>
            )}
            {state.status === "success" && state.reviews.length > 0 && (
                <ul aria-label="Reviews waiting for moderation" className="review-list">
                    {state.reviews.map((review) => (
                        <ModerationQueueItem
                            key={review.id}
                            review={review}
                            busy={pendingId !== null}
                            onModerate={handleModerate}
                        />
                    ))}
                </ul>
            )}
        </section>
    );
}
