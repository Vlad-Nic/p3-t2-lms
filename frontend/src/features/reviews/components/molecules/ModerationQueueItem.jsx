import { Link } from "react-router-dom";
import Button from "../../../../components/atoms/Button.jsx";
import RatingStars from "../atoms/RatingStars.jsx";

function formatDate(value) {
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? "" : date.toLocaleDateString();
}

function shortId(id) {
    return String(id ?? "").slice(0, 8);
}

export default function ModerationQueueItem({ review, courseTitle, busy = false, onModerate }) {
    const hidden = review.moderationStatus === "HIDDEN";
    return (
        <li aria-label={`Review of ${courseTitle || "course " + shortId(review.courseId)}`} className="m4-card">
            <div className="m5-moderation-heading">
                <RatingStars value={review.rating} />
                <span className={`m5-status m5-status--${hidden ? "hidden" : "visible"}`}>
                    {hidden ? "Hidden" : "Visible"}
                </span>
            </div>
            {review.comment ? <p>{review.comment}</p> : <p><em>No written review</em></p>}
            <small className="m5-meta">
                <Link to={`/courses/${review.courseId}/reviews`}>{courseTitle || `Course ${shortId(review.courseId)}`}</Link>
                {" · "}Learner {shortId(review.learnerId)}
                {" · "}{formatDate(review.createdAt)}
            </small>
            <div className="moderation-actions">
                {hidden ? (
                    <Button className="m4-button-primary" disabled={busy} onClick={() => onModerate(review, "VISIBLE")}>
                        Show again
                    </Button>
                ) : (
                    <Button className="m4-button-secondary" disabled={busy} onClick={() => onModerate(review, "HIDDEN")}>
                        Hide
                    </Button>
                )}
            </div>
        </li>
    );
}
