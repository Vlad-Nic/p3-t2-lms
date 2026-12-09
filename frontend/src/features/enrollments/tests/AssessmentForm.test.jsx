import {
    render,
    screen,
    fireEvent,
} from "@testing-library/react";

import AssessmentForm from
    "../components/organisms/AssessmentForm.jsx";

describe("AssessmentForm", () => {
    let onSubmit;
    let onCancel;

    beforeEach(() => {
        onSubmit = jest.fn();
        onCancel = jest.fn();
    });

    function renderForm(overrides = {}) {
        return render(
            <AssessmentForm
                onSubmit={onSubmit}
                {...overrides}
            />
        );
    }

    function getTitle() {
        return screen.getByRole("textbox", {
            name: "Assessment title",
        });
    }

    function getDescription() {
        return screen.getByRole("textbox", {
            name: "Description",
        });
    }

    function getPercentage() {
        return screen.getByRole("spinbutton", {
            name: "Passing percentage",
        });
    }

    function getSubmitButton(name = "Create draft") {
        return screen.getByRole("button", { name });
    }

    function submitForm() {
        fireEvent.submit(
            getSubmitButton().closest("form")
        );
    }

    function fillValidForm() {
        fireEvent.change(getTitle(), {
            target: {
                value: "Java Practice Assessment",
            },
        });

        fireEvent.change(getDescription(), {
            target: {
                value: "Practice Java concepts.",
            },
        });

        fireEvent.change(getPercentage(), {
            target: { value: "75" },
        });
    }

    describe("rendering and accessibility", () => {
        test("renders the default form heading", () => {
            renderForm();

            expect(
                screen.getByRole("heading", {
                    name: "Create assessment",
                    level: 2,
                })
            ).toBeInTheDocument();
        });

        test("renders an accessible title input", () => {
            renderForm();

            expect(getTitle()).toBeInTheDocument();
        });

        test("renders an accessible description input", () => {
            renderForm();

            expect(getDescription()).toBeInTheDocument();
        });

        test("renders an accessible percentage input", () => {
            renderForm();

            expect(getPercentage()).toBeInTheDocument();
        });

        test("renders the default submission button", () => {
            renderForm();

            expect(
                getSubmitButton()
            ).toBeInTheDocument();
        });

        test("uses the reusable form class", () => {
            renderForm();

            expect(
                getSubmitButton().closest("form")
            ).toHaveClass("m4-assessment-form");
        });

        test("supports a custom class name", () => {
            renderForm({
                className: "custom-assessment-form",
            });

            expect(
                getSubmitButton().closest("form")
            ).toHaveClass("custom-assessment-form");
        });

        test("supports a custom heading", () => {
            renderForm({
                heading: "Edit assessment",
            });

            expect(
                screen.getByRole("heading", {
                    name: "Edit assessment",
                })
            ).toBeInTheDocument();
        });

        test("supports a custom submission label", () => {
            renderForm({
                submitLabel: "Save changes",
            });

            expect(
                getSubmitButton("Save changes")
            ).toBeInTheDocument();
        });

        test("marks the title and percentage as required", () => {
            renderForm();

            expect(getTitle()).toBeRequired();
            expect(getPercentage()).toBeRequired();
            expect(getDescription()).not.toBeRequired();
        });

        test("provides the title length constraint", () => {
            renderForm();

            expect(getTitle()).toHaveAttribute(
                "maxlength",
                "255"
            );
        });

        test("provides percentage input constraints", () => {
            renderForm();

            expect(getPercentage()).toHaveAttribute(
                "min",
                "0"
            );

            expect(getPercentage()).toHaveAttribute(
                "max",
                "100"
            );

            expect(getPercentage()).toHaveAttribute(
                "step",
                "1"
            );
        });
    });

    describe("initial values", () => {
        test("initializes the title and description as empty", () => {
            renderForm();

            expect(getTitle()).toHaveValue("");
            expect(getDescription()).toHaveValue("");
        });

        test("initializes the passing percentage to 70", () => {
            renderForm();

            expect(getPercentage()).toHaveValue(70);
        });

        test("supports prepopulated assessment metadata", () => {
            renderForm({
                initialValues: {
                    title: "Existing assessment",
                    description: "Existing description",
                    passingPercentage: 85,
                },
            });

            expect(getTitle()).toHaveValue(
                "Existing assessment"
            );

            expect(getDescription()).toHaveValue(
                "Existing description"
            );

            expect(getPercentage()).toHaveValue(85);
        });

        test("preserves an initial percentage of zero", () => {
            renderForm({
                initialValues: {
                    passingPercentage: 0,
                },
            });

            expect(getPercentage()).toHaveValue(0);
        });

        test("uses defaults for missing initial fields", () => {
            renderForm({
                initialValues: {
                    title: "Existing assessment",
                },
            });

            expect(getTitle()).toHaveValue(
                "Existing assessment"
            );

            expect(getDescription()).toHaveValue("");
            expect(getPercentage()).toHaveValue(70);
        });

        test("handles null initial values", () => {
            renderForm({
                initialValues: null,
            });

            expect(getTitle()).toHaveValue("");
            expect(getDescription()).toHaveValue("");
            expect(getPercentage()).toHaveValue(70);
        });

        test("does not submit during initialization", () => {
            renderForm();

            expect(onSubmit).not.toHaveBeenCalled();
        });

        test("does not mutate the supplied initial values", () => {
            const initialValues = Object.freeze({
                title: "Original title",
                description: "Original description",
                passingPercentage: 70,
            });

            renderForm({ initialValues });

            fillValidForm();

            expect(initialValues).toEqual({
                title: "Original title",
                description: "Original description",
                passingPercentage: 70,
            });
        });
    });

    describe("title validation", () => {
        test.each([
            "",
            " ",
            "   ",
            "\t",
        ])(
            "rejects a blank title %p",
            title => {
                renderForm();

                fireEvent.change(getTitle(), {
                    target: { value: title },
                });

                submitForm();

                expect(onSubmit).not.toHaveBeenCalled();

                expect(
                    screen.getByText(
                        "Assessment title is required."
                    )
                ).toBeInTheDocument();

                expect(getTitle()).toHaveAttribute(
                    "aria-invalid",
                    "true"
                );
            }
        );

        test("rejects a title exceeding 255 characters", () => {
            renderForm();

            fireEvent.change(getTitle(), {
                target: {
                    value: "A".repeat(256),
                },
            });

            submitForm();

            expect(onSubmit).not.toHaveBeenCalled();

            expect(
                screen.getByText(
                    "Assessment title must not exceed 255 characters."
                )
            ).toBeInTheDocument();
        });

        test("accepts a title containing exactly 255 characters", () => {
            renderForm();

            const title = "A".repeat(255);

            fireEvent.change(getTitle(), {
                target: { value: title },
            });

            submitForm();

            expect(onSubmit).toHaveBeenCalledWith({
                title,
                description: "",
                passingPercentage: 70,
            });
        });

        test("clears the title error when corrected", () => {
            renderForm();

            submitForm();

            expect(
                screen.getByText(
                    "Assessment title is required."
                )
            ).toBeInTheDocument();

            fireEvent.change(getTitle(), {
                target: {
                    value: "Valid assessment",
                },
            });

            expect(
                screen.queryByText(
                    "Assessment title is required."
                )
            ).not.toBeInTheDocument();

            expect(getTitle()).not.toHaveAttribute(
                "aria-invalid",
                "true"
            );
        });
    });

    describe("percentage validation", () => {
        test("rejects an empty percentage", () => {
            renderForm();

            fillValidForm();

            fireEvent.change(getPercentage(), {
                target: { value: "" },
            });

            submitForm();

            expect(onSubmit).not.toHaveBeenCalled();

            expect(
                screen.getByText(
                    "Passing percentage is required."
                )
            ).toBeInTheDocument();
        });

        test.each([
            "-1",
            "-0.1",
            "100.1",
            "101",
        ])(
            "rejects an out-of-range percentage %s",
            value => {
                renderForm();

                fillValidForm();

                fireEvent.change(getPercentage(), {
                    target: { value },
                });

                submitForm();

                expect(onSubmit).not.toHaveBeenCalled();

                expect(
                    screen.getByText(
                        "Passing percentage must be between 0 and 100."
                    )
                ).toBeInTheDocument();

                expect(
                    getPercentage()
                ).toHaveAttribute(
                    "aria-invalid",
                    "true"
                );
            }
        );

        test.each([
            ["0", 0],
            ["50", 50],
            ["75", 75],
            ["100", 100],
        ])(
            "accepts a valid percentage of %s",
            (value, expected) => {
                renderForm();

                fillValidForm();

                fireEvent.change(getPercentage(), {
                    target: { value },
                });

                submitForm();

                expect(onSubmit).toHaveBeenCalledWith({
                    title: "Java Practice Assessment",
                    description: "Practice Java concepts.",
                    passingPercentage: expected,
                });
            }
        );

        test("rejects a fractional passing percentage without rounding", () => {
            renderForm();
            fillValidForm();
            fireEvent.change(getPercentage(), { target: { value: "75.5" } });
            submitForm();
            expect(onSubmit).not.toHaveBeenCalled();
            expect(screen.getByText("Passing percentage must be a whole number.")).toBeInTheDocument();
            expect(getPercentage()).toHaveAttribute("aria-invalid", "true");
            expect(getPercentage()).toHaveValue(75.5);
        });

        test("clears the percentage error when corrected", () => {
            renderForm();

            fillValidForm();

            fireEvent.change(getPercentage(), {
                target: { value: "101" },
            });

            submitForm();

            expect(
                screen.getByText(
                    "Passing percentage must be between 0 and 100."
                )
            ).toBeInTheDocument();

            fireEvent.change(getPercentage(), {
                target: { value: "80" },
            });

            expect(
                screen.queryByText(
                    "Passing percentage must be between 0 and 100."
                )
            ).not.toBeInTheDocument();

            expect(
                getPercentage()
            ).not.toHaveAttribute(
                "aria-invalid",
                "true"
            );
        });

        test("displays both validation errors when multiple fields are invalid", () => {
            renderForm();

            fireEvent.change(getPercentage(), {
                target: { value: "" },
            });

            submitForm();

            expect(
                screen.getByText(
                    "Assessment title is required."
                )
            ).toBeInTheDocument();

            expect(
                screen.getByText(
                    "Passing percentage is required."
                )
            ).toBeInTheDocument();

            expect(onSubmit).not.toHaveBeenCalled();
        });
    });

    describe("successful submission", () => {
        test("submits the expected assessment payload", () => {
            renderForm();

            fillValidForm();

            fireEvent.click(getSubmitButton());

            expect(onSubmit).toHaveBeenCalledTimes(1);

            expect(onSubmit).toHaveBeenCalledWith({
                title: "Java Practice Assessment",
                description: "Practice Java concepts.",
                passingPercentage: 75,
            });
        });

        test("trims the title and description", () => {
            renderForm();

            fireEvent.change(getTitle(), {
                target: {
                    value: "  Java Assessment  ",
                },
            });

            fireEvent.change(getDescription(), {
                target: {
                    value: "  Java practice.  ",
                },
            });

            submitForm();

            expect(onSubmit).toHaveBeenCalledWith({
                title: "Java Assessment",
                description: "Java practice.",
                passingPercentage: 70,
            });
        });

        test("allows an empty description", () => {
            renderForm();

            fireEvent.change(getTitle(), {
                target: {
                    value: "Java Assessment",
                },
            });

            submitForm();

            expect(onSubmit).toHaveBeenCalledWith({
                title: "Java Assessment",
                description: "",
                passingPercentage: 70,
            });
        });

        test("converts a whitespace-only description to an empty string", () => {
            renderForm();

            fireEvent.change(getTitle(), {
                target: {
                    value: "Java Assessment",
                },
            });

            fireEvent.change(getDescription(), {
                target: { value: "   " },
            });

            submitForm();

            expect(onSubmit).toHaveBeenCalledWith({
                title: "Java Assessment",
                description: "",
                passingPercentage: 70,
            });
        });

        test("does not include unrelated assessment metadata", () => {
            renderForm({
                initialValues: {
                    id: 25,
                    courseId: 101,
                    status: "DRAFT",
                    title: "Existing assessment",
                    description: "Description",
                    passingPercentage: 70,
                },
            });

            submitForm();

            expect(onSubmit).toHaveBeenCalledWith({
                title: "Existing assessment",
                description: "Description",
                passingPercentage: 70,
            });
        });

        test("preserves entered values after submission", () => {
            renderForm();

            fillValidForm();

            submitForm();

            expect(getTitle()).toHaveValue(
                "Java Practice Assessment"
            );

            expect(getDescription()).toHaveValue(
                "Practice Java concepts."
            );

            expect(getPercentage()).toHaveValue(75);
        });

        test("allows submission after correcting invalid fields", () => {
            renderForm();

            submitForm();

            expect(onSubmit).not.toHaveBeenCalled();

            fillValidForm();

            submitForm();

            expect(onSubmit).toHaveBeenCalledTimes(1);
        });
    });

    describe("busy and disabled states", () => {
        test("enables form controls by default", () => {
            renderForm();

            expect(getTitle()).toBeEnabled();
            expect(getDescription()).toBeEnabled();
            expect(getPercentage()).toBeEnabled();
            expect(getSubmitButton()).toBeEnabled();
        });

        test.each([
            { busy: true },
            { disabled: true },
        ])(
            "disables all form controls when %p",
            props => {
                renderForm(props);

                expect(getTitle()).toBeDisabled();
                expect(getDescription()).toBeDisabled();
                expect(getPercentage()).toBeDisabled();
                expect(
                    getSubmitButton(props.busy ? "Saving..." : "Create draft")
                ).toBeDisabled();
            }
        );

        test("displays a saving label while busy", () => {
            renderForm({
                busy: true,
            });

            expect(
                getSubmitButton("Saving...")
            ).toBeDisabled();
        });

        test("does not display a saving label when only disabled", () => {
            renderForm({
                disabled: true,
            });

            expect(getSubmitButton()).toBeDisabled();
        });

        test.each([
            { busy: true },
            { disabled: true },
        ])(
            "prevents direct form submission when %p",
            props => {
                renderForm({
                    ...props,
                    initialValues: {
                        title: "Valid assessment",
                        passingPercentage: 70,
                    },
                });

                const button = getSubmitButton(
                    props.busy
                        ? "Saving..."
                        : "Create draft"
                );

                fireEvent.submit(
                    button.closest("form")
                );

                expect(onSubmit).not.toHaveBeenCalled();
            }
        );

        test("restores form controls when the operation finishes", () => {
            const { rerender } = renderForm({
                busy: true,
            });

            rerender(
                <AssessmentForm
                    onSubmit={onSubmit}
                    busy={false}
                />
            );

            expect(getTitle()).toBeEnabled();
            expect(getDescription()).toBeEnabled();
            expect(getPercentage()).toBeEnabled();
            expect(getSubmitButton()).toBeEnabled();
        });
    });

    describe("cancellation", () => {
        test("does not render Cancel without a callback", () => {
            renderForm();

            expect(
                screen.queryByRole("button", {
                    name: "Cancel",
                })
            ).not.toBeInTheDocument();
        });

        test("renders Cancel when a callback is supplied", () => {
            renderForm({ onCancel });

            expect(
                screen.getByRole("button", {
                    name: "Cancel",
                })
            ).toBeEnabled();
        });

        test("notifies the parent when Cancel is clicked", () => {
            renderForm({ onCancel });

            fireEvent.click(
                screen.getByRole("button", {
                    name: "Cancel",
                })
            );

            expect(onCancel).toHaveBeenCalledTimes(1);
            expect(onSubmit).not.toHaveBeenCalled();
        });

        test("uses a non-submitting cancellation button", () => {
            renderForm({ onCancel });

            expect(
                screen.getByRole("button", {
                    name: "Cancel",
                })
            ).toHaveAttribute("type", "button");
        });

        test.each([
            { busy: true },
            { disabled: true },
        ])(
            "disables cancellation when %p",
            props => {
                renderForm({
                    onCancel,
                    ...props,
                });

                const cancelButton =
                    screen.getByRole("button", {
                        name: "Cancel",
                    });

                expect(cancelButton).toBeDisabled();

                fireEvent.click(cancelButton);

                expect(onCancel).not.toHaveBeenCalled();
            }
        );
    });
});
