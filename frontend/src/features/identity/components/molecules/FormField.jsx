import TextInput from "../../../../components/atoms/TextInput.jsx";

// Molecule: label + input + error message, wired together for screen readers.
export default function FormField({ id, label, type = "text", value, onChange, error, autoComplete }) {
    const errorId = `${id}-error`;
    return (
        <div className="form-field">
            <label htmlFor={id}>{label}</label>
            <TextInput
                id={id}
                type={type}
                value={value}
                onChange={onChange}
                invalid={Boolean(error)}
                describedBy={error ? errorId : undefined}
                autoComplete={autoComplete}
            />
            {error && (
                <p id={errorId} className="form-field__error">
                    {error}
                </p>
            )}
        </div>
    );
}
