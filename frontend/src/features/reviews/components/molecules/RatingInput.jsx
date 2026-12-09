import "../../reviews.css";

export default function RatingInput({ value, onChange, name = "rating", max = 5, disabled = false }) {
    return (
        <fieldset className="rating-input" disabled={disabled}>
            <legend>Your rating</legend>
            {Array.from({ length: max }, (_, index) => {
                const stars = index + 1;
                return (
                    <label key={stars}>
                        <input
                            type="radio"
                            name={name}
                            value={stars}
                            checked={value === stars}
                            onChange={() => onChange(stars)}
                        />
                        <span aria-hidden="true">{stars <= (value ?? 0) ? "★" : "☆"}</span>
                        <span className="visually-hidden">{stars === 1 ? "1 star" : `${stars} stars`}</span>
                    </label>
                );
            })}
        </fieldset>
    );
}
