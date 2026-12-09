// Atom: plain button. No business logic; everything comes from props.
export default function Button({ children, type = "button", disabled = false, onClick, ...rest }) {
    return (
        <button type={type} disabled={disabled} onClick={onClick} {...rest}>
            {children}
        </button>
    );
}
