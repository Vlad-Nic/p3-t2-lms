import { render, screen, fireEvent, act } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import CourseEnrollmentAction from "../components/organisms/CourseEnrollmentAction.jsx";
import { enrollmentService } from "../services/enrollmentService.js";

jest.mock("../services/enrollmentService.js", () => ({ enrollmentService: { getEnrollments: jest.fn(), enroll: jest.fn(), getEnrollment: jest.fn() } }));
const enrollment = { id: 25, courseId: 101, learnerId: 10, status: "ACTIVE" };
function open() { return render(<MemoryRouter><CourseEnrollmentAction courseId="101" learnerId={10} /></MemoryRouter>); }
let confirmSpy;
beforeEach(() => {
    jest.resetAllMocks();
    enrollmentService.getEnrollments.mockResolvedValue([]);
    enrollmentService.enroll.mockResolvedValue(enrollment);
    confirmSpy = jest.spyOn(window, "confirm").mockReturnValue(true);
});
afterEach(() => confirmSpy.mockRestore());

test("invalid enrollment list is recoverable without attempting an enrollment", async () => {
    enrollmentService.getEnrollments.mockResolvedValueOnce(null);
    open();
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to check your enrollment");
    expect(screen.queryByRole("button", { name: "Enroll now" })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Check enrollment status" }));
    expect(await screen.findByRole("button", { name: "Enroll now" })).toBeEnabled();
    expect(enrollmentService.enroll).not.toHaveBeenCalled();
});
test("another learner's enrollment and absent entries do not block enrollment", async () => {
    enrollmentService.getEnrollments.mockResolvedValue([null, { ...enrollment, learnerId: 11 }]);
    open();
    expect(await screen.findByRole("button", { name: "Enroll now" })).toBeEnabled();
});
test.each([null, { ...enrollment, learnerId: 11 }, { ...enrollment, courseId: 102 }, { ...enrollment, status: "CANCELLED" }])("invalid write response requires reconciliation: %j", async response => {
    enrollmentService.enroll.mockResolvedValueOnce(response);
    open();
    fireEvent.click(await screen.findByRole("button", { name: "Enroll now" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to confirm enrollment");
    expect(screen.queryByRole("button", { name: "Enroll now" })).not.toBeInTheDocument();
    expect(enrollmentService.enroll).toHaveBeenCalledWith(101);
    enrollmentService.getEnrollments.mockResolvedValueOnce([enrollment]);
    fireEvent.click(screen.getByRole("button", { name: "Check enrollment status" }));
    expect(await screen.findByText("You are already enrolled in this course.")).toBeInTheDocument();
    expect(enrollmentService.enroll).toHaveBeenCalledTimes(1);
});
test.each(["resolve", "reject"])("ignores pending enrollment status request after unmount (%s)", async outcome => {
    let resolve, reject;
    enrollmentService.getEnrollments.mockReturnValue(new Promise((r, j) => { resolve = r; reject = j; }));
    const { unmount } = open();
    expect(screen.getByRole("status")).toHaveTextContent("Checking enrollment...");
    unmount();
    await act(async () => { if (outcome === "resolve") resolve([enrollment]); else reject(new Error("Offline")); });
    expect(enrollmentService.enroll).not.toHaveBeenCalled();
});

test("polls UUID enrollment until confirmed", async () => {
 const courseId="21000000-0000-4000-8000-000000000001";
 const record={id:"11111111-1111-4111-8111-111111111111",courseId,learnerId:10,status:"PENDING"};
 enrollmentService.enroll.mockResolvedValue(record);
 enrollmentService.getEnrollment.mockResolvedValue({...record,status:"CONFIRMED"});
 render(<MemoryRouter><CourseEnrollmentAction courseId={courseId} learnerId={10}/></MemoryRouter>);
 fireEvent.click(await screen.findByRole("button",{name:"Enroll now"}));
 expect(await screen.findByText(/Enrollment pending/)).toBeInTheDocument();
 expect(await screen.findByText("Successfully enrolled in the course.",{},{timeout:3000})).toBeInTheDocument();
 expect(enrollmentService.enroll).toHaveBeenCalledWith(courseId);
 expect(enrollmentService.getEnrollment).toHaveBeenCalledWith(record.id);
});
