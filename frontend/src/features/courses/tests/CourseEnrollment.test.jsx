import { render, screen, fireEvent, act } from "@testing-library/react";
import { MemoryRouter, Routes, Route } from "react-router-dom";
import CourseDetailsRoute from "../pages/CourseDetailsRoute.jsx";
import { enrollmentService } from "../../enrollments/services/enrollmentService.js";
import { saveSession, clearSession } from "../../identity/services/session.js";

jest.mock("../../enrollments/services/enrollmentService.js", () => ({
    enrollmentService: { getEnrollments: jest.fn(), enroll: jest.fn() },
}));

const course = { id: 101, title: "Java Basics", description: "Variables and loops.", status: "PUBLISHED", isActive: true };
const enrollment = { id: 25, courseId: 101, learnerId: 10, status: "ACTIVE" };
let confirmSpy;

beforeEach(() => {
    jest.resetAllMocks();
    enrollmentService.getEnrollments.mockResolvedValue([]);
    enrollmentService.enroll.mockResolvedValue(enrollment);
    confirmSpy = jest.spyOn(window, "confirm").mockReturnValue(true);
});
afterEach(() => { confirmSpy.mockRestore(); clearSession(); });

function open(roles = ["LEARNER"], overrides = {}) {
    if (roles) saveSession({ accessToken: "test-token", user: { id: 10, roles } });
    return render(<MemoryRouter initialEntries={["/courses/101"]}>
        <Routes>
            <Route path="/courses/:courseId" element={<CourseDetailsRoute loadCourse={async () => ({ ...course, ...overrides })} />} />
            <Route path="/my-learning" element={<h1>My Learning destination</h1>} />
        </Routes>
    </MemoryRouter>);
}

test("a learner confirms enrollment using the existing M4 service and can open My Learning", async () => {
    open();
    fireEvent.click(await screen.findByRole("button", { name: "Enroll now" }));
    expect(confirmSpy).toHaveBeenCalledWith("Are you sure you want to enroll in this course?");
    expect(enrollmentService.enroll).toHaveBeenCalledTimes(1);
    expect(enrollmentService.enroll).toHaveBeenCalledWith(101);
    expect(await screen.findByText("Successfully enrolled in the course.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("link", { name: "Go to My Learning" }));
    expect(await screen.findByRole("heading", { name: "My Learning destination" })).toBeInTheDocument();
});

test("declined confirmation performs no write", async () => {
    confirmSpy.mockReturnValue(false);
    open();
    fireEvent.click(await screen.findByRole("button", { name: "Enroll now" }));
    expect(enrollmentService.enroll).not.toHaveBeenCalled();
});

test.each(["ACTIVE", "COMPLETED"])("%s enrollment prevents duplicate writes", async status => {
    enrollmentService.getEnrollments.mockResolvedValue([{ ...enrollment, status }]);
    open();
    expect(await screen.findByText("You are already enrolled in this course.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Enroll now" })).not.toBeInTheDocument();
    expect(enrollmentService.enroll).not.toHaveBeenCalled();
});

test("a cancelled enrollment can be reactivated and unrelated courses do not block enrollment", async () => {
    enrollmentService.getEnrollments.mockResolvedValue([
        { ...enrollment, status: "CANCELLED" }, { ...enrollment, courseId: 102 },
    ]);
    open();
    fireEvent.click(await screen.findByRole("button", { name: "Enroll now" }));
    expect(await screen.findByText("Successfully enrolled in the course.")).toBeInTheDocument();
});

test.each([["TRAINER"], ["ADMIN"], [null]])("non-learners cannot initiate enrollment (%j)", async role => {
    // Each array row supplies a single role string; null represents no session.
    open(role === null ? null : [role]);
    await screen.findByRole("heading", { name: "Java Basics" });
    expect(screen.queryByRole("region", { name: "Course enrollment" })).not.toBeInTheDocument();
    expect(enrollmentService.getEnrollments).not.toHaveBeenCalled();
});

test.each([{ status: "DRAFT" }, { status: "ARCHIVED" }, { isActive: false }])("ineligible courses hide the action (%j)", async overrides => {
    open(["LEARNER"], overrides);
    await screen.findByRole("heading", { name: "Java Basics" });
    expect(screen.queryByRole("region", { name: "Course enrollment" })).not.toBeInTheDocument();
    expect(enrollmentService.getEnrollments).not.toHaveBeenCalled();
});

test("status read failure offers recovery without a write", async () => {
    enrollmentService.getEnrollments.mockRejectedValueOnce(new Error("offline"));
    open();
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to check your enrollment");
    expect(screen.queryByRole("button", { name: "Enroll now" })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Check enrollment status" }));
    expect(await screen.findByRole("button", { name: "Enroll now" })).toBeEnabled();
    expect(enrollmentService.enroll).not.toHaveBeenCalled();
});

test("pending submission prevents a second write", async () => {
    let resolve;
    enrollmentService.enroll.mockReturnValue(new Promise(done => { resolve = done; }));
    open();
    fireEvent.click(await screen.findByRole("button", { name: "Enroll now" }));
    const button = screen.getByRole("button", { name: "Enrolling..." });
    expect(button).toBeDisabled();
    fireEvent.click(button);
    expect(enrollmentService.enroll).toHaveBeenCalledTimes(1);
    await act(async () => { resolve(enrollment); });
    expect(await screen.findByText("Successfully enrolled in the course.")).toBeInTheDocument();
});

test("ambiguous submission failure reconciles persisted state before permitting another write", async () => {
    enrollmentService.getEnrollments.mockResolvedValueOnce([]).mockResolvedValueOnce([enrollment]);
    enrollmentService.enroll.mockRejectedValueOnce(new Error("response lost"));
    open();
    fireEvent.click(await screen.findByRole("button", { name: "Enroll now" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to confirm enrollment");
    fireEvent.click(screen.getByRole("button", { name: "Check enrollment status" }));
    expect(await screen.findByText("You are already enrolled in this course.")).toBeInTheDocument();
    expect(enrollmentService.enroll).toHaveBeenCalledTimes(1);
});

test("a rejected write can be retried after checking enrollment status", async () => {
    enrollmentService.enroll.mockRejectedValueOnce(new Error("rejected"));
    open();
    fireEvent.click(await screen.findByRole("button", { name: "Enroll now" }));
    await screen.findByRole("alert");
    fireEvent.click(screen.getByRole("button", { name: "Check enrollment status" }));
    fireEvent.click(await screen.findByRole("button", { name: "Enroll now" }));
    expect(await screen.findByText("Successfully enrolled in the course.")).toBeInTheDocument();
    expect(enrollmentService.enroll).toHaveBeenCalledTimes(2);
});
