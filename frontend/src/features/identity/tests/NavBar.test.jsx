import { render, screen, fireEvent } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import NavBar from "../../../components/organisms/NavBar.jsx";

function renderNav(user, onLogout = jest.fn()) {
    render(
        <MemoryRouter>
            <NavBar user={user} onLogout={onLogout} />
        </MemoryRouter>,
    );

    return onLogout;
}

test("a learner sees only shared and learner links", () => {
    renderNav({firstName: "Liam", roles: ["LEARNER"] });
    expect(screen.getByRole("link", { name: "Dashboard" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Course catalogue" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "My learning" })).toHaveAttribute("href", "/my-learning");
    expect(screen.queryByRole("link", { name: "Trainer workspace" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Manage assessments" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Admin" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Manage users" })).not.toBeInTheDocument();
});

test("a trainer sees only shared and trainer links", () => {
    renderNav({firstName: "Tina",roles: ["TRAINER"] });
    expect(screen.getByRole("link", { name: "Dashboard" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Course catalogue" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Trainer workspace" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Manage assessments" })).toHaveAttribute("href", "/trainer/assessments");
    expect(screen.queryByRole("link", { name: "My learning" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Admin" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Manage users" })).not.toBeInTheDocument();
});

test("an admin sees shared and administrator links", () => {
    renderNav({firstName: "Alice", roles: ["ADMIN"] });
    expect(screen.getByRole("link", { name: "Dashboard" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Course catalogue" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Trainer workspace" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Admin" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Manage users" })).toHaveAttribute("href", "/admin/users");
    expect(screen.queryByRole("link", { name: "My learning" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Manage assessments" })).not.toBeInTheDocument();
});

test("an admin with the trainer role sees both sets of links, and Log out calls onLogout", () => {
    const onLogout = renderNav({firstName: "Alice",roles: ["ADMIN", "TRAINER"] });
    expect(screen.getByRole("link", { name: "Dashboard" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Course catalogue" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Trainer workspace" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Manage assessments" })).toHaveAttribute("href", "/trainer/assessments");
    expect(screen.getByRole("link", { name: "Admin" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Manage users" })).toHaveAttribute("href", "/admin/users");
    expect(screen.queryByRole("link", { name: "My learning" })).not.toBeInTheDocument();
    expect(screen.getByText("Alice (ADMIN, TRAINER)")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Log out" }));
    expect(onLogout).toHaveBeenCalledTimes(1);
});