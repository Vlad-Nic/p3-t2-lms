// Atom: plain input. Controlled entirely through props.
export default function TextInput({ id, type = "text", value, onChange, invalid = false, describedBy, ...rest }) {
    return (
        <input
            id={id}
            name={id}
            type={type}
            value={value}
            onChange={onChange}
            aria-invalid={invalid}
            aria-describedby={describedBy}
            {...rest}
        />
    );
}
