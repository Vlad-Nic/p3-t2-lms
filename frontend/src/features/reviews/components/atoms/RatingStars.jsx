import "../../reviews.css";

export default function RatingStars({ value = 0, max = 5 }) {
    const rounded = Math.round(Math.min(Math.max(value, 0), max));
    const label = `${Number(value).toFixed(1)} out of ${max} stars`;

    return (
        <span role="img" aria-label={label} className="rating-stars">
            {Array.from({ length: max }, (_, index) => (
                <span key={index} aria-hidden="true">
                    {index < rounded ? "★" : "☆"}
                </span>
            ))}
        </span>
    );
}
