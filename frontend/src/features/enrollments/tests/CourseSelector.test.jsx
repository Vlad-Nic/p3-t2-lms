import {
    render,
    screen,
    fireEvent,
    within,
} from "@testing-library/react";

import CourseSelector from
    "../components/molecules/CourseSelector.jsx";

describe("CourseSelector", () => {
    const courses = [
        {
            id: 101,
            title: "Java Fundamentals",
        },
        {
            id: 102,
            title: "Foundations of SQL",
        },
        {
            id: 103,
            title: "Build with JavaScript",
        },
    ];

    let onChange;

    beforeEach(() => {
        onChange = jest.fn();
    });

    function renderSelector(overrides = {}) {
        return render(
            <CourseSelector
                courses={courses}
                value={101}
                onChange={onChange}
                {...overrides}
            />
        );
    }

    describe("rendering and accessibility", () => {
        test("renders an accessible course selector", () => {
            renderSelector();

            expect(
                screen.getByRole("combobox", {
                    name: "Course",
                })
            ).toBeInTheDocument();
        });

        test("supports a custom label", () => {
            renderSelector({
                label: "Assessment course",
            });

            expect(
                screen.getByRole("combobox", {
                    name: "Assessment course",
                })
            ).toBeInTheDocument();
        });

        test("renders all supplied courses", () => {
            renderSelector();

            const selector = screen.getByRole("combobox");

            for (const course of courses) {
                expect(
                    within(selector).getByRole("option", {
                        name: course.title,
                    })
                ).toHaveValue(String(course.id));
            }
        });

        test("preserves the supplied course order", () => {
            renderSelector();

            const options = screen.getAllByRole("option");

            expect(
                options.map(option => option.textContent)
            ).toEqual([
                "Select a course",
                "Java Fundamentals",
                "Foundations of SQL",
                "Build with JavaScript",
            ]);
        });

        test("renders the default placeholder option", () => {
            renderSelector();

            expect(
                screen.getByRole("option", {
                    name: "Select a course",
                })
            ).toHaveValue("");
        });

        test("applies the reusable selector class", () => {
            renderSelector();

            expect(
                screen.getByRole("combobox")
                    .closest(".m4-course-selector")
            ).toBeInTheDocument();
        });

        test("supports a custom class name", () => {
            renderSelector({
                className: "trainer-course-field",
            });

            expect(
                screen.getByRole("combobox")
                    .closest(".m4-course-selector")
            ).toHaveClass("trainer-course-field");
        });

        test("associates the label with the correct selector", () => {
            render(
                <>
                    <CourseSelector
                        courses={courses}
                        value={101}
                        label="First course"
                        onChange={onChange}
                    />

                    <CourseSelector
                        courses={courses}
                        value={102}
                        label="Second course"
                        onChange={onChange}
                    />
                </>
            );

            const first = screen.getByRole("combobox", {
                name: "First course",
            });

            const second = screen.getByRole("combobox", {
                name: "Second course",
            });

            expect(first).toHaveValue("101");
            expect(second).toHaveValue("102");
            expect(first.id).not.toBe(second.id);
        });
    });

    describe("controlled selection", () => {
        test.each([
            [101, "101"],
            [102, "102"],
            [103, "103"],
            ["102", "102"],
        ])(
            "displays the selected course for value %p",
            (value, expected) => {
                renderSelector({ value });

                expect(
                    screen.getByRole("combobox")
                ).toHaveValue(expected);
            }
        );

        test.each([
            null,
            undefined,
            "",
            999,
        ])(
            "displays the placeholder for an unavailable selection %p",
            value => {
                renderSelector({ value });

                expect(
                    screen.getByRole("combobox")
                ).toHaveValue("");
            }
        );

        test("updates the selection when the parent value changes", () => {
            const { rerender } = renderSelector();

            expect(
                screen.getByRole("combobox")
            ).toHaveValue("101");

            rerender(
                <CourseSelector
                    courses={courses}
                    value={103}
                    onChange={onChange}
                />
            );

            expect(
                screen.getByRole("combobox")
            ).toHaveValue("103");
        });

        test("returns to the placeholder when the selected course is removed", () => {
            const { rerender } = renderSelector();

            rerender(
                <CourseSelector
                    courses={courses.slice(1)}
                    value={101}
                    onChange={onChange}
                />
            );

            expect(
                screen.getByRole("combobox")
            ).toHaveValue("");
        });

        test("does not call onChange during initial rendering", () => {
            renderSelector();

            expect(onChange).not.toHaveBeenCalled();
        });
    });

    describe("selection events", () => {
        test("notifies the parent with the numeric course ID", () => {
            renderSelector();

            fireEvent.change(
                screen.getByRole("combobox"),
                {
                    target: { value: "102" },
                }
            );

            expect(onChange).toHaveBeenCalledTimes(1);
            expect(onChange).toHaveBeenCalledWith(102);
        });

        test("preserves string course identifiers", () => {
            renderSelector({
                courses: [
                    { id: "101", title: "Java" },
                    { id: "102", title: "SQL" },
                ],
                value: "101",
            });

            fireEvent.change(
                screen.getByRole("combobox"),
                {
                    target: { value: "102" },
                }
            );

            expect(onChange).toHaveBeenCalledWith("102");
        });

        test("notifies the parent with null when selection is cleared", () => {
            renderSelector();

            fireEvent.change(
                screen.getByRole("combobox"),
                {
                    target: { value: "" },
                }
            );

            expect(onChange).toHaveBeenCalledTimes(1);
            expect(onChange).toHaveBeenCalledWith(null);
        });

        test("remains controlled until the parent updates its value", () => {
            renderSelector();

            fireEvent.change(
                screen.getByRole("combobox"),
                {
                    target: { value: "103" },
                }
            );

            expect(onChange).toHaveBeenCalledWith(103);

            expect(
                screen.getByRole("combobox")
            ).toHaveValue("101");
        });
    });

    describe("disabled and empty states", () => {
        test("is enabled when courses are available", () => {
            renderSelector();

            expect(
                screen.getByRole("combobox")
            ).toBeEnabled();
        });

        test("is disabled when explicitly requested", () => {
            renderSelector({
                disabled: true,
            });

            expect(
                screen.getByRole("combobox")
            ).toBeDisabled();
        });

        test("preserves the selected course while disabled", () => {
            renderSelector({
                disabled: true,
                value: 102,
            });

            expect(
                screen.getByRole("combobox")
            ).toHaveValue("102");
        });

        test("does not notify the parent when disabled", () => {
            renderSelector({
                disabled: true,
            });

            fireEvent.change(
                screen.getByRole("combobox"),
                {
                    target: { value: "102" },
                }
            );

            expect(onChange).not.toHaveBeenCalled();
        });

        test.each([
            [],
            null,
            undefined,
        ])(
            "disables selection when courses are unavailable: %p",
            unavailableCourses => {
                renderSelector({
                    courses: unavailableCourses,
                });

                expect(
                    screen.getByRole("combobox")
                ).toBeDisabled();

                expect(
                    screen.getByRole("option", {
                        name: "No courses available",
                    })
                ).toBeInTheDocument();

                expect(
                    screen.getAllByRole("option")
                ).toHaveLength(1);
            }
        );

        test("does not notify the parent when no courses are available", () => {
            renderSelector({
                courses: [],
            });

            fireEvent.change(
                screen.getByRole("combobox"),
                {
                    target: { value: "" },
                }
            );

            expect(onChange).not.toHaveBeenCalled();
        });

        test("becomes enabled when courses become available", () => {
            const { rerender } = renderSelector({
                courses: [],
            });

            expect(
                screen.getByRole("combobox")
            ).toBeDisabled();

            rerender(
                <CourseSelector
                    courses={courses}
                    value={101}
                    onChange={onChange}
                />
            );

            expect(
                screen.getByRole("combobox")
            ).toBeEnabled();

            expect(
                screen.getByRole("combobox")
            ).toHaveValue("101");
        });
    });
});