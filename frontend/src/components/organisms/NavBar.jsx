import { NavLink } from "react-router-dom";
import Button from "../atoms/Button.jsx";
import { NAV_ITEMS } from "../../config/navigation.js";
import { hasAnyRole } from "../../features/identity/auth/roles.js";

// Organism: shows only the links the user's roles allow, the user's name, any extra
// actions passed in (e.g. the notification bell), and Log out.
// Look: classes from src/styles/theme.css (the current page gets a citron underline).
export default function NavBar({ user, onLogout, actions }) {
    const items = NAV_ITEMS.filter((item) => hasAnyRole(user, item.roles));
    return (
        <nav aria-label="Main" className="lms-nav">
            <strong className="lms-nav__brand">LMS</strong>
            <ul className="lms-nav__links">
                {items.map((item) => (
                    <li key={item.to}>
                        {/* end: "/admin" must not also look active on "/admin/users" (a separate nav item). */}
                        <NavLink to={item.to} end={items.some((other) => other.to.startsWith(`${item.to}/`))}>
                            {item.label}
                        </NavLink>
                    </li>
                ))}
            </ul>
            <span className="lms-nav__user">
                {user.firstName} ({user.roles.join(", ")})
            </span>
            {actions}
            <Button onClick={onLogout}>Log out</Button>
        </nav>
    );
}
